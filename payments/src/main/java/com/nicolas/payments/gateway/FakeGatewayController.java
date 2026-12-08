package com.nicolas.payments.gateway;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/fake-gateway")
@RequiredArgsConstructor
public class FakeGatewayController {

    private final FakeGatewayService fakeGatewayService;

    @PostMapping("/charge")
    @ResponseStatus(HttpStatus.OK)
    public ChargeResponse charge(@RequestBody @Valid ChargeRequest request) {
        return fakeGatewayService.charge(request);
    }

    @GetMapping("/mode")
    @ResponseStatus(HttpStatus.OK)
    public GatewayModeResponse getMode() {
        return new GatewayModeResponse(fakeGatewayService.getMode());
    }

    @PostMapping("/mode/{mode}")
    @ResponseStatus(HttpStatus.OK)
    public GatewayModeResponse changeMode(@PathVariable GatewayMode mode) {
        return new GatewayModeResponse(fakeGatewayService.changeMode(mode));
    }
}
