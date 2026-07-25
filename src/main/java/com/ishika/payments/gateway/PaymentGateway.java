package com.ishika.payments.gateway;

import com.ishika.payments.bankingSystem.BankingSystem;
import com.ishika.payments.model.PaymentRequest;

public abstract class PaymentGateway {
   protected BankingSystem bankingSystem;
   public PaymentGateway(){
       this.bankingSystem=null;
   }
    public boolean processPayment(PaymentRequest request){
        if(!validatePayment(request)){
            System.out.println("Validation failed");
            return false;
        }
        if(!initiatePayment(request)){
            System.out.println("Initiation of payment failed");
            return false;
        }
        if(!confirmPayment(request)){
            System.out.println("Confirmation of payment failed");
            return false;
        }
        return true;
    }

    // Steps to be implemented by concrete gateways
    public abstract boolean validatePayment(PaymentRequest request);
    public abstract boolean initiatePayment(PaymentRequest request);
    public abstract boolean confirmPayment(PaymentRequest request);
}
