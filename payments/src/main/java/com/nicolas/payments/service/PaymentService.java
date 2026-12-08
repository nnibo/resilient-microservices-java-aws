package com.nicolas.payments.service;

import com.nicolas.payments.client.PaymentGatewayClient;
import com.nicolas.payments.dto.OrderCreatedEvent;
import com.nicolas.payments.dto.PaymentProcessedEvent;
import com.nicolas.payments.dto.PaymentResponse;
import com.nicolas.payments.exception.PaymentNotFoundException;
import com.nicolas.payments.gateway.ChargeRequest;
import com.nicolas.payments.gateway.ChargeResponse;
import com.nicolas.payments.gateway.ChargeStatus;
import com.nicolas.payments.model.Payment;
import com.nicolas.payments.model.PaymentStatus;
import com.nicolas.payments.repository.PaymentRepository;
import io.awspring.cloud.sqs.annotation.SqsListener;
import io.awspring.cloud.sqs.operations.SqsTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final SqsTemplate sqsTemplate;
    private final PaymentRepository paymentRepository;
    private final PaymentGatewayClient paymentGatewayClient;

    @Value("${aws.sqs.payment.queue}")
    private String paymentProcessedQueue;

    @Transactional(readOnly = true)
    public PaymentResponse findByOrderId(UUID orderId) {
        return paymentRepository.findByOrderId(orderId)
                .map(PaymentResponse::from)
                .orElseThrow(() -> new PaymentNotFoundException(orderId));
    }

    @SqsListener("${aws.sqs.order.queue}")
    public void processPayment(OrderCreatedEvent event) {
        UUID orderId = event.orderId();
        log.info("Order received: {}", orderId);

        Optional<Payment> existingPayment = paymentRepository.findByOrderId(orderId);
        if (existingPayment.isPresent()) {
            log.info("Payment already processed for order {}, republishing result", orderId);
            publishPaymentProcessed(existingPayment.get());
            return;
        }

        ChargeResponse charge = paymentGatewayClient.charge(new ChargeRequest(orderId, event.amount()));
        Payment payment = new Payment(orderId, event.amount(), toPaymentStatus(charge.status()));

        try {
            paymentRepository.saveAndFlush(payment);
        } catch (DataIntegrityViolationException e) {
            log.info("Payment for order {} saved by a concurrent delivery, republishing result", orderId);
            Payment savedPayment = paymentRepository.findByOrderId(orderId).orElseThrow(() -> e);
            publishPaymentProcessed(savedPayment);
            return;
        }

        log.info("Payment {} for order {}", payment.getStatus(), orderId);
        publishPaymentProcessed(payment);
    }

    private void publishPaymentProcessed(Payment payment) {
        sqsTemplate.send(paymentProcessedQueue, new PaymentProcessedEvent(payment.getOrderId(), payment.getStatus()));
    }

    private PaymentStatus toPaymentStatus(ChargeStatus chargeStatus) {
        return switch (chargeStatus) {
            case APPROVED -> PaymentStatus.APPROVED;
            case DECLINED -> PaymentStatus.DECLINED;
        };
    }
}
