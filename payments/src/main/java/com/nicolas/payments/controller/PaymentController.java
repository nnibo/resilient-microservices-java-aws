package com.nicolas.payments.controller;

import com.nicolas.payments.dto.PaymentResponse;
import com.nicolas.payments.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public PaymentResponse findByOrderId(@RequestParam UUID orderId) {
        return paymentService.findByOrderId(orderId);
    }

}
