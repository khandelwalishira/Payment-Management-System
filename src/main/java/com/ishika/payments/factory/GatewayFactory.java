package com.ishika.payments.factory;

import org.springframework.stereotype.Component;

import com.ishika.payments.gateway.PaymentGateway;
import com.ishika.payments.gateway.PaytmPaymentGateway;
import com.ishika.payments.gateway.RazorpayGateway;
import com.ishika.payments.gateway.proxy.PaymentGatewayProxy;

@Component
public class GatewayFactory {

    private final PaytmPaymentGateway paytmGateway;
    private final RazorpayGateway razorGateway;

    public GatewayFactory(PaytmPaymentGateway paytmGateway, RazorpayGateway razorGateway) {
        this.paytmGateway = paytmGateway;
        this.razorGateway = razorGateway;
    }

    public PaymentGateway getGateway(GatewayType type) {
        if (type == GatewayType.PAYTM) {
            return new PaymentGatewayProxy(paytmGateway, 3);
        } else {
            return new PaymentGatewayProxy(razorGateway, 1);
        }
    }
}
