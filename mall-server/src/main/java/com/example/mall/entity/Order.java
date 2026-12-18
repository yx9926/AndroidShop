package com.example.mall.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "request_id"}))
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, unique = true)
    public String orderNo;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "request_id", length = 64)
    public String requestId;

    @com.fasterxml.jackson.annotation.JsonIgnore
    public String requestHash;

    @Column(nullable = false, name = "user_id")
    public Long userId;

    @Column(nullable = false, precision = 12, scale = 2)
    public BigDecimal total;

    @Column(nullable = false)
    public String receiver;

    @Column(nullable = false)
    public String phone;

    @Column(nullable = false)
    public String address;

    @Column(nullable = false)
    public LocalDateTime createdAt;

    public enum Status { 待付款, 待发货, 待收货, 待完成, 已完成, 已取消, 退款审核中, 已退款 }

    // Existing orders predate simulated payments. Only new checkouts start unpaid.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(16) default '已完成'")
    public Status status = Status.待付款;

    public LocalDateTime closedAt, refundAt;
    public String closeReason, refundReason, refundResult, beforeRefund;
    public Long couponId;
    @Column(precision=12, scale=2)
    public BigDecimal discount;

    public LocalDateTime paidAt, shippedAt, receivedAt, completedAt;
}
