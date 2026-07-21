package com.ishika.payments.factory;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum GatewayType {
    PAYTM,
    RAZORPAY;

    @JsonCreator
    public static GatewayType from(String value) {
        if (value == null) return null;
        try {
            return GatewayType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
