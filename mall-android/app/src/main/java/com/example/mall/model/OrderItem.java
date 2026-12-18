package com.example.mall.model;

import java.math.BigDecimal;

public class OrderItem {
    public long id, orderId, productId;
    public String name, cover;
    public int quantity;
    public boolean reviewed;
    public BigDecimal price;
}
