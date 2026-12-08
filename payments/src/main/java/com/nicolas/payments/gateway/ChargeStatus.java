package com.nicolas.payments.gateway;

// O gateway imita uma empresa externa, então tem o próprio enum em vez de reusar o PaymentStatus
public enum ChargeStatus {
    APPROVED,
    DECLINED
}
