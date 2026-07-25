package com.ishika.payments.model;

public class PaymentRequest {
    public String sender;
    public String receiver;
    public Double amount;
    public String currency;
    public String gatewayType;

    // Default constructor for JSON deserialization
    public PaymentRequest() {}

    public PaymentRequest(String sender, String receiver, Double amt, String curr, String gatewayType) {
        this.sender   = sender;
        this.receiver = receiver;
        this.amount   = amt;
        this.currency = curr;
        this.gatewayType = gatewayType;
    }
}
