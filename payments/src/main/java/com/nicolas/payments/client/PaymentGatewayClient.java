package com.nicolas.payments.client;

import com.nicolas.payments.gateway.ChargeRequest;
import com.nicolas.payments.gateway.ChargeResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

// Chama o gateway de pagamento por HTTP, como se fosse uma empresa externa.
// Respostas 4xx viram HttpClientErrorException, 5xx viram HttpServerErrorException,
// e falha de conexão ou timeout vira ResourceAccessException.
@Component
@RequiredArgsConstructor
public class PaymentGatewayClient {

    private final RestClient paymentGatewayRestClient;

    @Retry(name = "paymentGateway")
    @CircuitBreaker(name = "paymentGateway")
    public ChargeResponse charge(ChargeRequest request) {
        return paymentGatewayRestClient.post()
                .uri("/fake-gateway/charge")
                .body(request)
                .retrieve()
                .body(ChargeResponse.class);
    }
}
