package com.example.mall;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, unique = true)
    public String orderNo;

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
