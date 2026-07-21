package com.ishika.payments.bankingSystem;

import java.util.Random;

public class PayTmBankingSystem implements BankingSystem{
    private Random rand = new Random();

    public PayTmBankingSystem() {}

    @Override
    public boolean processPayment(double amount) {
        // Simulate 20% success
        int r = rand.nextInt(100);
        return r < 80;
    }

}
