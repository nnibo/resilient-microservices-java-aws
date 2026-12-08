package com.nicolas.orders.dto;

import java.util.UUID;

// Recebido da fila resilient-payment-processed com o resultado do pagamento. O Payments publica.
public record PaymentProcessedEvent(
        UUID orderId,
        PaymentStatus status
) {
}
