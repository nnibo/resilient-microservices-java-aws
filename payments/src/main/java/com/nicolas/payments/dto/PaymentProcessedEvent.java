package com.nicolas.payments.dto;

import com.nicolas.payments.model.PaymentStatus;

import java.util.UUID;

public record PaymentProcessedEvent(
        UUID orderId,
        PaymentStatus status
) {
}
