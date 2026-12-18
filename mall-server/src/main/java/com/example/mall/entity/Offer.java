package com.example.mall.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;

@Entity
@Table(name="shop_offers")
public class Offer {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    public Long id;
    @Column(precision=12,scale=2) public BigDecimal thresholdAmount, amount;
    public LocalDateTime expiresAt;
    public boolean welcome;
}
