package com.ishika.payments.bankingSystem;

import java.util.Random;

public class RazorPayBankingSystem implements BankingSystem{

    private Random rand = new Random();

    public RazorPayBankingSystem() {}

    @Override
    public boolean processPayment(double amount) {
        System.out.println("[BankingSystem-Razorpay] Processing payment of " + amount + "...");
        // Simulate 90% success
        int r = rand.nextInt(100);
        return r < 90;
    }

}
