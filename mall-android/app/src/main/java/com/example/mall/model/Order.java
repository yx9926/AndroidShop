package com.example.mall.model;

import java.math.BigDecimal;
import java.util.List;

public class Order {
    public long id, userId;
    public String status, paidAt, shippedAt, receivedAt, completedAt;
    public String orderNo, receiver, phone, address, createdAt;
    public BigDecimal total, discount;
    public String closedAt, closeReason, refundAt, refundReason, refundResult;
    public List<OrderItem> items;
}
