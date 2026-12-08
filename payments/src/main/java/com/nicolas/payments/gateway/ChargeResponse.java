package com.nicolas.payments.gateway;

import java.util.UUID;

public record ChargeResponse(
        UUID orderId,
        ChargeStatus status
) {
}
