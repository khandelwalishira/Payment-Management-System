package com.ishika.payments.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ishika.payments.factory.GatewayFactory;
import com.ishika.payments.factory.GatewayType;
import com.ishika.payments.gateway.PaymentGateway;
import com.ishika.payments.model.PaymentRequest;
import com.ishika.payments.service.PaymentService;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final GatewayFactory gatewayFactory;

    @Autowired
    public PaymentController(PaymentService paymentService, GatewayFactory gatewayFactory) {
        this.paymentService = paymentService;
        this.gatewayFactory = gatewayFactory;
    }

    @PostMapping("/payNow")
    public ResponseEntity<Boolean> handlePayment(@RequestBody PaymentRequest req) {
        GatewayType gatewayType = GatewayType.from(req.gatewayType);
        if (gatewayType == null) {
            return ResponseEntity.badRequest().body(false);
        }
        PaymentGateway paymentGateway = gatewayFactory.getGateway(gatewayType);
        paymentService.setGateway(paymentGateway);
        boolean result = paymentService.processPayment(req);
        return ResponseEntity.ok(result);
    }
}
