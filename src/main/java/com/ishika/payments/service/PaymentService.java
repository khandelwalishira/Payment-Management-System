package com.ishika.payments.service;

import org.springframework.stereotype.Service;

import com.ishika.payments.gateway.PaymentGateway;
import com.ishika.payments.model.PaymentRequest;

@Service
public class PaymentService {
    // processPayment depends on payment provider

    private PaymentGateway paymentGateway;

    public PaymentService() {
        this.paymentGateway = null;
    }

    public void setGateway(PaymentGateway g) {
        this.paymentGateway = g;
    }

    public boolean processPayment(PaymentRequest pr){
        if (paymentGateway == null) {
            System.out.println("[PaymentService] No payment gateway selected.");
            return false;
        }

        return paymentGateway.processPayment(pr);
    }
}
