package com.nicolas.payments.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class RestClientConfig {

    // Connect timeout: tempo máximo para abrir a conexão com o gateway.
    // Read timeout: tempo máximo esperando a resposta depois de conectado (é o que pega o modo SLOW).
    // Usamos o HttpClient do próprio Java (JdkClientHttpRequestFactory) porque nele os dois timeouts
    // viram ResourceAccessException, que é a exceção configurada no retry e no circuit breaker.
    // Com a SimpleClientHttpRequestFactory, o read timeout estourava ao ler o corpo e virava
    // uma RestClientException genérica, que o retry e o circuit breaker ignoravam.
    @Bean
    public RestClient paymentGatewayRestClient(
            @Value("${payment-gateway.base-url}") String baseUrl,
            @Value("${payment-gateway.connect-timeout}") Duration connectTimeout,
            @Value("${payment-gateway.read-timeout}") Duration readTimeout) {

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }
}
