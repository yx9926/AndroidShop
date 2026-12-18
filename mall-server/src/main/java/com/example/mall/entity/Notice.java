package com.example.mall.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;

@Entity
@Table(name="shop_notices")
public class Notice {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    public Long id;
    public Long userId, orderId;
    public String content;
    public LocalDateTime createdAt;
    public boolean seen;
}
