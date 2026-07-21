package com.ishika.payments.model;

import com.ishika.payments.factory.GatewayType;

public class PaymentRequest {
    public String sender;
    public String receiver;
    public Double amount;
    public String currency;
    public GatewayType gatewayType;

    // Default constructor for JSON deserialization
    public PaymentRequest() {}

    public PaymentRequest(String sender, String receiver, double amt, String curr, GatewayType gatewayType) {
        this.sender   = sender;
        this.receiver = receiver;
        this.amount   = amt;
        this.currency = curr;
        this.gatewayType = gatewayType;
    }
}
