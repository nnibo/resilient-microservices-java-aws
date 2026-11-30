package com.nicolas.orders.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.UUID;

@ResponseStatus(HttpStatus.CONFLICT)
public class MenuItemInUseException extends RuntimeException {

    public MenuItemInUseException(UUID id) {
        super("Menu item has orders and cannot be deleted: " + id);
    }
}
