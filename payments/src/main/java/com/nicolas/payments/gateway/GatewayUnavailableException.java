package com.nicolas.payments.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class GatewayUnavailableException extends RuntimeException {

    public GatewayUnavailableException() {
        super("Fake gateway is in ERROR mode");
    }
}
