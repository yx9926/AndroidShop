package com.example.mall.model;

import java.math.BigDecimal;
import java.util.List;

public class CheckoutRequest {
    public String requestId, receiver, phone, address;
    public BigDecimal expectedTotal;
    public List<Long> cartItemIds;
    public Long productId;
    public Integer quantity;
}
