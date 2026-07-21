package com.ishika.payments.gateway;

import org.springframework.stereotype.Component;

import com.ishika.payments.bankingSystem.PayTmBankingSystem;
import com.ishika.payments.model.PaymentRequest;

@Component
public class RazorpayGateway extends PaymentGateway{
    public RazorpayGateway(){
        this.bankingSystem=new PayTmBankingSystem();
    }
    @Override
    public boolean validatePayment(PaymentRequest request) {
        System.out.println("[Razorpay] Validating payment for " + request.sender + ".");
        if (request.amount <= 0) {
            return false;
        }
        return true;
    }

    @Override
    public boolean initiatePayment(PaymentRequest request) {
        System.out.println("[Razorpay] Initiating payment of " + request.amount
                + " " + request.currency + " for " + request.sender + ".");
        return bankingSystem.processPayment(request.amount);
    }

    @Override
    public boolean confirmPayment(PaymentRequest request) {
        System.out.println("[Razorpay] Confirming payment for " + request.sender + ".");
        // Confirmation always succeeds in this simulation
        return true;
    }
}
