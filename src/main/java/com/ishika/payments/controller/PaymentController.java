package com.ishika.payments.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.ishika.payments.entity.Payment;
import com.ishika.payments.entity.PaymentAudit;
import com.ishika.payments.entity.PaymentStatus;
import com.ishika.payments.factory.GatewayFactory;
import com.ishika.payments.factory.GatewayType;
import com.ishika.payments.gateway.PaymentGateway;
import com.ishika.payments.model.PaymentRequest;
import com.ishika.payments.service.PaymentService;

import java.util.List;
import java.util.HashMap;
import java.util.Map;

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

    /**
     * Process a new payment
     */
    @PostMapping("/payNow")
    public ResponseEntity<Map<String, Object>> handlePayment(@RequestBody PaymentRequest req) {
        GatewayType gatewayType = GatewayType.from(req.gatewayType);
        if (gatewayType == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "Invalid gateway type");
            return ResponseEntity.badRequest().body(response);
        }
        
        PaymentGateway paymentGateway = gatewayFactory.getGateway(gatewayType);
        paymentService.setGateway(paymentGateway);
        boolean result = paymentService.processPayment(req);
        
        Map<String, Object> response = new HashMap<>();
        response.put("success", result);
        response.put("message", result ? "Payment processed successfully" : "Payment processing failed");
        
        return ResponseEntity.ok(response);
    }

    /**
     * Get payment details by ID
     */
    @GetMapping("/{paymentId}")
    public ResponseEntity<Payment> getPayment(@PathVariable Long paymentId) {
        Payment payment = paymentService.getPaymentById(paymentId);
        if (payment == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(payment);
    }

    /**
     * Get all payments by sender
     */
    @GetMapping("/sender/{sender}")
    public ResponseEntity<List<Payment>> getPaymentsBySender(@PathVariable String sender) {
        List<Payment> payments = paymentService.getPaymentsBySender(sender);
        return ResponseEntity.ok(payments);
    }

    /**
     * Get all payments by receiver
     */
    @GetMapping("/receiver/{receiver}")
    public ResponseEntity<List<Payment>> getPaymentsByReceiver(@PathVariable String receiver) {
        List<Payment> payments = paymentService.getPaymentsByReceiver(receiver);
        return ResponseEntity.ok(payments);
    }

    /**
     * Get all payments by status
     */
    @GetMapping("/status/{status}")
    public ResponseEntity<List<Payment>> getPaymentsByStatus(@PathVariable String status) {
        try {
            PaymentStatus paymentStatus = PaymentStatus.valueOf(status.toUpperCase());
            List<Payment> payments = paymentService.getPaymentsByStatus(paymentStatus);
            return ResponseEntity.ok(payments);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Get audit trail for a payment
     */
    @GetMapping("/{paymentId}/audit")
    public ResponseEntity<List<PaymentAudit>> getPaymentAudit(@PathVariable Long paymentId) {
        List<PaymentAudit> audits = paymentService.getPaymentAudit(paymentId);
        return ResponseEntity.ok(audits);
    }

    /**
     * Retry a failed payment
     */
    @PostMapping("/{paymentId}/retry")
    public ResponseEntity<Map<String, Object>> retryPayment(
            @PathVariable Long paymentId,
            @RequestParam(defaultValue = "3") int maxRetries) {
        
        boolean result = paymentService.retryPayment(paymentId, maxRetries);
        
        Map<String, Object> response = new HashMap<>();
        response.put("success", result);
        response.put("message", result ? "Payment retry initiated" : "Payment retry failed");
        response.put("paymentId", paymentId);
        
        return ResponseEntity.ok(response);
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "Payments API");
        return ResponseEntity.ok(response);
    }
}
