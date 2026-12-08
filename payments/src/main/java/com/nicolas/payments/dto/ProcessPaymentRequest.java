package com.nicolas.payments.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

// Corpo do POST /payments temporário: os mesmos dados que vão chegar na mensagem da fila order-created
public record ProcessPaymentRequest(
        @NotNull
        UUID orderId,

        @NotNull
        @DecimalMin(value = "0.01")
        @Digits(integer = 8, fraction = 2)
        BigDecimal amount
) {
}
