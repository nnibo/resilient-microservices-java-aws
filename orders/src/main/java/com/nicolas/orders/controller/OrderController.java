package com.nicolas.orders.controller;

import com.nicolas.orders.dto.CreateOrderRequest;
import com.nicolas.orders.dto.OrderResponse;
import com.nicolas.orders.service.OrderService;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<OrderResponse> findAll() {
        return orderService.findAll();
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public OrderResponse findById(@PathVariable UUID id) {
        return orderService.findById(id);
    }

    @PostMapping
    @RateLimiter(name = "createOrder")
    public ResponseEntity<OrderResponse> createOrder(@RequestHeader("Idempotency-Key") UUID idempotencyKey,
                                                     @RequestBody @Valid CreateOrderRequest orderRequest) {
        OrderResponse orderResponse = orderService.createOrder(idempotencyKey, orderRequest);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(orderResponse.id())
                .toUri();
        return ResponseEntity.created(location).body(orderResponse);
    }
}
