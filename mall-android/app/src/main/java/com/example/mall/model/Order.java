package com.example.mall.model;

import java.math.BigDecimal;
import java.util.List;

public class Order {
    public long id, userId;
    public String orderNo, receiver, phone, address, createdAt;
    public BigDecimal total;
    public List<OrderItem> items;
}
