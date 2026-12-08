package com.nicolas.orders.messaging;

import com.nicolas.orders.dto.PaymentProcessedEvent;
import com.nicolas.orders.service.OrderService;
import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// Consome o resultado do pagamento. Se o método lançar exceção, a mensagem não é apagada,
// volta para a fila depois do visibility timeout e, após o máximo de recebimentos, vai para a DLQ.
@Component
@RequiredArgsConstructor
public class PaymentProcessedListener {

    private final OrderService orderService;

    @SqsListener("${aws.sqs.payment.queue}")
    public void onPaymentProcessed(PaymentProcessedEvent event) {
        orderService.applyPaymentResult(event);
    }
}
