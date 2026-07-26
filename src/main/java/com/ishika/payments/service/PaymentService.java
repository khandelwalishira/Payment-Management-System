package com.ishika.payments.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ishika.payments.entity.Payment;
import com.ishika.payments.entity.PaymentAudit;
import com.ishika.payments.entity.PaymentStatus;
import com.ishika.payments.gateway.PaymentGateway;
import com.ishika.payments.model.PaymentRequest;
import com.ishika.payments.repo.PaymentRepository;
import com.ishika.payments.repo.PaymentAuditRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class PaymentService {

    private PaymentGateway paymentGateway;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentAuditRepository auditRepository;

    public PaymentService() {
        this.paymentGateway = null;
    }

    public void setGateway(PaymentGateway g) {
        this.paymentGateway = g;
    }

    /**
     * Process payment and save to database
     */
    public boolean processPayment(PaymentRequest pr) {
        if (paymentGateway == null) {
            System.out.println("[PaymentService] No payment gateway selected.");
            return false;
        }

        // Create payment record
        Payment payment = new Payment();
        payment.setSender(pr.sender);
        payment.setReceiver(pr.receiver);
        payment.setAmount(new BigDecimal(pr.amount));
        payment.setCurrency(pr.currency);
        payment.setGatewayType(pr.gatewayType);
        payment.setStatus(PaymentStatus.PENDING);
        payment.setReferenceNumber(generateReferenceNumber());
        payment.setRetryCount(0);

        // Save initial payment record
        payment = paymentRepository.save(payment);
        Long paymentId = payment.getId();

        // Log audit entry
        createAuditEntry(paymentId, "INITIATED", PaymentStatus.PENDING.toString(), 
                        "Payment initiated for " + pr.sender);

        try {
            // Update status to IN_PROGRESS
            payment.setStatus(PaymentStatus.IN_PROGRESS);
            paymentRepository.save(payment);
            createAuditEntry(paymentId, "PROCESSING", PaymentStatus.IN_PROGRESS.toString(), 
                            "Gateway processing started");

            // Process through gateway
            boolean result = paymentGateway.processPayment(pr);

            if (result) {
                // Mark as completed
                payment.setStatus(PaymentStatus.COMPLETED);
                payment.setTransactionId(generateTransactionId());
                payment.setCompletedAt(LocalDateTime.now());
                paymentRepository.save(payment);
                createAuditEntry(paymentId, "COMPLETED", PaymentStatus.COMPLETED.toString(), 
                                "Payment completed successfully");
            } else {
                // Mark as failed
                payment.setStatus(PaymentStatus.FAILED);
                payment.setErrorMessage("Payment processing failed at gateway");
                payment.setRetryCount(payment.getRetryCount() + 1);
                paymentRepository.save(payment);
                createAuditEntry(paymentId, "FAILED", PaymentStatus.FAILED.toString(), 
                                "Payment failed at gateway processing");
            }

            return result;

        } catch (Exception e) {
            // Mark as failed with error
            payment.setStatus(PaymentStatus.FAILED);
            payment.setErrorMessage(e.getMessage());
            payment.setRetryCount(payment.getRetryCount() + 1);
            paymentRepository.save(payment);
            createAuditEntry(paymentId, "ERROR", PaymentStatus.FAILED.toString(), 
                            "Exception occurred: " + e.getMessage());
            return false;
        }
    }

    /**
     * Retry a failed payment
     */
    public boolean retryPayment(Long paymentId, int maxRetries) {
        Payment payment = paymentRepository.findById(paymentId).orElse(null);
        
        if (payment == null) {
            return false;
        }

        if (payment.getStatus() != PaymentStatus.FAILED) {
            return false;
        }

        if (payment.getRetryCount() >= maxRetries) {
            return false;
        }

        // Create new payment request
        PaymentRequest request = new PaymentRequest();
        request.sender = payment.getSender();
        request.receiver = payment.getReceiver();
        request.amount = payment.getAmount().doubleValue();
        request.currency = payment.getCurrency();
        request.gatewayType = payment.getGatewayType();

        payment.setRetryCount(payment.getRetryCount() + 1);
        payment.setStatus(PaymentStatus.PENDING);
        paymentRepository.save(payment);

        return processPayment(request);
    }

    /**
     * Get payment by ID
     */
    @Transactional(readOnly = true)
    public Payment getPaymentById(Long id) {
        return paymentRepository.findById(id).orElse(null);
    }

    /**
     * Get all payments by sender
     */
    @Transactional(readOnly = true)
    public List<Payment> getPaymentsBySender(String sender) {
        return paymentRepository.findBySender(sender);
    }

    /**
     * Get all payments by receiver
     */
    @Transactional(readOnly = true)
    public List<Payment> getPaymentsByReceiver(String receiver) {
        return paymentRepository.findByReceiver(receiver);
    }

    /**
     * Get all payments by status
     */
    @Transactional(readOnly = true)
    public List<Payment> getPaymentsByStatus(PaymentStatus status) {
        return paymentRepository.findByStatus(status);
    }

    /**
     * Get audit trail for a payment
     */
    @Transactional(readOnly = true)
    public List<PaymentAudit> getPaymentAudit(Long paymentId) {
        return auditRepository.findByPaymentId(paymentId);
    }

    /**
     * Create audit entry
     */
    private void createAuditEntry(Long paymentId, String action, String status, String details) {
        PaymentAudit audit = new PaymentAudit();
        audit.setPaymentId(paymentId);
        audit.setAction(action);
        audit.setStatus(status);
        audit.setDetails(details);
        auditRepository.save(audit);
    }

    /**
     * Generate unique transaction ID
     */
    private String generateTransactionId() {
        return "TXN-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /**
     * Generate unique reference number
     */
    private String generateReferenceNumber() {
        return "REF-" + System.nanoTime() + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
