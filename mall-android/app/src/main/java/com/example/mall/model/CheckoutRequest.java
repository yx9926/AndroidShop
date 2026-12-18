package com.example.mall.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class CheckoutRequest {
    public String requestId, receiver, phone, address;
    public BigDecimal expectedTotal;
    public Map<Long, BigDecimal> expectedPrices;
    public List<Long> cartItemIds;
    public Long productId, couponId;
    public Integer quantity;
}
