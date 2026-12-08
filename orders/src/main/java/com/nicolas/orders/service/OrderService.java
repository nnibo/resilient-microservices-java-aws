package com.nicolas.orders.service;

import com.nicolas.orders.dto.CreateOrderRequest;
import com.nicolas.orders.dto.OrderCreatedEvent;
import com.nicolas.orders.dto.OrderResponse;
import com.nicolas.orders.dto.PaymentProcessedEvent;
import com.nicolas.orders.exception.IdempotencyKeyConflictException;
import com.nicolas.orders.exception.MenuItemNotFoundException;
import com.nicolas.orders.exception.OrderNotFoundException;
import com.nicolas.orders.model.MenuItem;
import com.nicolas.orders.model.Order;
import com.nicolas.orders.model.OrderStatus;
import com.nicolas.orders.repository.MenuItemRepository;
import com.nicolas.orders.repository.OrderRepository;
import io.awspring.cloud.sqs.operations.SqsTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final MenuItemRepository menuItemRepository;
    private final SqsTemplate sqsTemplate;

    @Value("${aws.sqs.order.queue}")
    private String orderCreatedQueue;

    public List<OrderResponse> findAll(){
        return orderRepository.findAll().stream()
                .map(OrderResponse::from)
                .toList();
    }

    public OrderResponse findById(UUID id) {
        return OrderResponse.from(getOrderById(id));
    }

    private Order getOrderById(UUID id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    public OrderResponse createOrder(UUID idempotencyKey ,CreateOrderRequest orderRequest) {
        Optional<Order> existingOrder = orderRepository.findByIdempotencyKey(idempotencyKey);
        if(existingOrder.isPresent()) {
            return replay(existingOrder.get(), orderRequest);
        }

        MenuItem orderMenuItem = menuItemRepository.findById(orderRequest.menuItemId())
                .orElseThrow(() -> new MenuItemNotFoundException(orderRequest.menuItemId()));

        Order savedOrder;
        try {
            // Usamos saveAndFlush porque ele envia o INSERT para o banco nesta exata linha.
            // Assim, se a chave já existir, o erro da constraint estoura aqui dentro do try e cai no catch.
            // Hoje este método não tem @Transactional, então até o .save() faria o commit na hora.
            // Mas, se o método tivesse @Transactional, o .save() só enviaria o INSERT no commit, no fim do método:
            // com 2 reqs simultâneas com a mesma chave, as 2 não achariam o pedido na busca, as 2 passariam pelo try,
            // e a segunda daria erro de constraint no commit, já fora do try, devolvendo 500 em vez do pedido.
            // O saveAndFlush garante o comportamento certo nos dois casos.
            Order newOrder = new Order(idempotencyKey, orderMenuItem, orderRequest.quantity());
            savedOrder = orderRepository.saveAndFlush(newOrder);
        } catch(DataIntegrityViolationException e){
            Order winnerOrder = orderRepository.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> e);
            return replay(winnerOrder, orderRequest);
        }

        // O evento só é publicado depois que o pedido está gravado, para o Payments nunca receber um pedido que não existe.
        log.info("Order {} created, publishing OrderCreatedEvent", savedOrder.getId());
        publishOrderCreated(savedOrder);
        return OrderResponse.from(savedOrder);
    }

    // Se a req chegar com a mesma key e dados diferentes, da 422, sem essa função nos retornariamos o pedido criado posteriormente com a mesma chave
    // Se o item ou a quantidade forem diferentes, a requisição não é uma repetição:
    // é a mesma chave usada para um pedido diferente. A exceção é lançada, e o cliente recebe 422.
    private OrderResponse replay(Order existingOrder, CreateOrderRequest orderRequest) {
        boolean sameMenuItem = existingOrder.getMenuItem().getId().equals(orderRequest.menuItemId());
        boolean sameQuantity = existingOrder.getQuantity() == orderRequest.quantity();

        if (!sameMenuItem || !sameQuantity) {
            throw new IdempotencyKeyConflictException(existingOrder.getIdempotencyKey());
        }

        // Se o pedido foi gravado mas o envio para a fila falhou, ele ficaria PENDING para sempre.
        // Quando o cliente repete a requisição com a mesma chave, publicamos de novo.
        // Não tem risco de cobrar duas vezes: o Payments é idempotente pelo orderId.
        if (existingOrder.getStatus() == OrderStatus.PENDING) {
            log.info("Order {} is still PENDING, republishing OrderCreatedEvent", existingOrder.getId());
            publishOrderCreated(existingOrder);
        }

        return OrderResponse.from(existingOrder);
    }

    private void publishOrderCreated(Order order) {
        sqsTemplate.send(orderCreatedQueue, new OrderCreatedEvent(order.getId(), order.getAmount()));
    }

    // Chamado pelo PaymentProcessedListener. O @Transactional faz o UPDATE ser gravado sozinho no fim do método,
    // porque o Hibernate percebe que o status do pedido mudou (dirty checking).
    @Transactional
    public void applyPaymentResult(PaymentProcessedEvent event) {
        Order order = getOrderById(event.orderId());

        // Idempotência: a mesma mensagem pode chegar mais de uma vez. Se o pedido já saiu de PENDING, só ignora.
        if (order.getStatus() != OrderStatus.PENDING) {
            log.info("Order {} already {}, ignoring duplicate payment result", order.getId(), order.getStatus());
            return;
        }

        switch (event.status()) {
            case APPROVED -> order.markAsPaid();
            case DECLINED -> order.markAsRejected();
        }
        log.info("Order {} updated to {}", order.getId(), order.getStatus());
    }

}
