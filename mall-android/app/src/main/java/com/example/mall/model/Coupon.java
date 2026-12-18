package com.example.mall.model;

public class Coupon {
    public Long id;
    public long offerId;
    public java.math.BigDecimal amount, thresholdAmount;
    public String state, expiresAt;
    public String label() { return "满 " + thresholdAmount.toPlainString() + " 减 " + amount.toPlainString(); }
}
