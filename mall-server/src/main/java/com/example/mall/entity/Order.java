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
}
