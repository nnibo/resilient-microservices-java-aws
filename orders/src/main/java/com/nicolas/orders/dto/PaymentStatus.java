package com.nicolas.orders.dto;

// Mesmos valores do PaymentStatus do Payments, porque chega pela mensagem como texto ("APPROVED" / "DECLINED").
public enum PaymentStatus {
    APPROVED,
    DECLINED
}
