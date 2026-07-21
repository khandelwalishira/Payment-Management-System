package com.ishika.payments.gateway;

import org.springframework.stereotype.Component;

import com.ishika.payments.bankingSystem.PayTmBankingSystem;
import com.ishika.payments.model.PaymentRequest;

@Component
public class PaytmPaymentGateway extends PaymentGateway{

    public PaytmPaymentGateway(){
        this.bankingSystem=new PayTmBankingSystem();
    }
    @Override
    public boolean validatePayment(PaymentRequest request) {
        System.out.println("[Paytm] Validating payment for " + request.sender + ".");
        if (request.amount <= 0 || !"INR".equals(request.currency)) {
            return false;
        }
        return true;
    }

    @Override
    public boolean initiatePayment(PaymentRequest request) {
        System.out.println("[Paytm] Initiating payment of " + request.amount
                + " " + request.currency + " for " + request.sender + ".");
        return bankingSystem.processPayment(request.amount);
    }

    @Override
    public boolean confirmPayment(PaymentRequest request) {
        System.out.println("[Paytm] Confirming payment for " + request.sender + ".");
        // Confirmation always succeeds in this simulation
        return true;
    }
}
