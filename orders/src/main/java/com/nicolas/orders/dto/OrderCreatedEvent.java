package com.nicolas.orders.dto;

import java.math.BigDecimal;
import java.util.UUID;

// Publicado na fila resilient-order-created quando um pedido novo é criado. O Payments consome.
public record OrderCreatedEvent(
        UUID orderId,
        BigDecimal amount
) {
}
