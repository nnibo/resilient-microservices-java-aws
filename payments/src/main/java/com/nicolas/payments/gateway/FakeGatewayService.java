package com.nicolas.payments.gateway;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Service
public class FakeGatewayService {

    // Cobranças acima deste valor são recusadas, para a demo ter pedidos REJECTED
    private static final BigDecimal DECLINE_ABOVE = new BigDecimal("500.00");

    // O modo fica em memória: vale só para esta instância e volta a NORMAL quando a aplicação reinicia
    private final AtomicReference<GatewayMode> mode = new AtomicReference<>(GatewayMode.NORMAL);

    // Idempotência do gateway: uma cobrança por orderId.
    // Um timeout no cliente não quer dizer que a cobrança falhou, só que ele não sabe o resultado.
    // Quando o retry manda a mesma cobrança de novo, o gateway devolve o resultado que já tem em vez de cobrar outra vez.
    // Guardamos um CompletableFuture, e não a resposta pronta, para cobrir o caso em que a repetição chega
    // enquanto a primeira cobrança ainda está em andamento (modo SLOW): a repetição espera e recebe o mesmo resultado.
    // Fica em memória, como o modo: some quando a aplicação reinicia. Um gateway real guardaria em banco, com prazo de expiração.
    private final ConcurrentMap<UUID, CompletableFuture<ChargeResponse>> charges = new ConcurrentHashMap<>();

    private final Duration slowDelay;

    public FakeGatewayService(@Value("${fake-gateway.slow-delay:5s}") Duration slowDelay) {
        this.slowDelay = slowDelay;
    }

    public GatewayMode getMode() {
        return mode.get();
    }

    public GatewayMode changeMode(GatewayMode newMode) {
        GatewayMode previous = mode.getAndSet(newMode);
        log.info("Fake gateway mode changed from {} to {}", previous, newMode);
        return newMode;
    }

    public ChargeResponse charge(ChargeRequest request) {
        GatewayMode currentMode = mode.get();
        log.info("Fake gateway received charge for order {} with amount {} in mode {}",
                request.orderId(), request.amount(), currentMode);

        // No modo ERROR o gateway recusa a requisição antes de cobrar, então nada é registrado
        // e uma nova tentativa pode cobrar normalmente depois.
        if (currentMode == GatewayMode.ERROR) {
            throw new GatewayUnavailableException();
        }

        // putIfAbsent é atômico: se duas requisições do mesmo pedido chegarem juntas, só uma registra a cobrança.
        CompletableFuture<ChargeResponse> newCharge = new CompletableFuture<>();
        CompletableFuture<ChargeResponse> existingCharge = charges.putIfAbsent(request.orderId(), newCharge);
        if (existingCharge != null) {
            log.info("Fake gateway already has a charge for order {}, returning the same result", request.orderId());
            return existingCharge.join();
        }

        try {
            ChargeResponse response = process(request, currentMode);
            newCharge.complete(response);
            return response;
        } catch (RuntimeException e) {
            // A cobrança não aconteceu: tira o registro para uma próxima tentativa poder cobrar.
            charges.remove(request.orderId(), newCharge);
            newCharge.completeExceptionally(e);
            throw e;
        }
    }

    private ChargeResponse process(ChargeRequest request, GatewayMode currentMode) {
        if (currentMode == GatewayMode.SLOW) {
            sleep();
        }

        ChargeStatus status = request.amount().compareTo(DECLINE_ABOVE) > 0
                ? ChargeStatus.DECLINED
                : ChargeStatus.APPROVED;

        log.info("Fake gateway {} charge for order {}", status, request.orderId());
        return new ChargeResponse(request.orderId(), status);
    }

    private void sleep() {
        try {
            Thread.sleep(slowDelay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Fake gateway was interrupted while in SLOW mode", e);
        }
    }
}
