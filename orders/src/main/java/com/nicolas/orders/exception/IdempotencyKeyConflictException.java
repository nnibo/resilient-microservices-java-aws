package com.nicolas.orders.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.UUID;

@ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
public class IdempotencyKeyConflictException extends RuntimeException {

    public IdempotencyKeyConflictException(UUID idempotencyKey) {
        super("Idempotency-Key already used with a different payload: " + idempotencyKey);
    }
}