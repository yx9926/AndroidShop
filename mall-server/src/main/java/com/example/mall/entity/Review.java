package com.example.mall.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;

@Entity
@Table(name="shop_reviews", uniqueConstraints=@UniqueConstraint(columnNames={"order_id","product_id"}))
public class Review {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    public Long id;
    @com.fasterxml.jackson.annotation.JsonIgnore public Long orderId;
    public Long productId;
    public String content;
    public int rating;
    public LocalDateTime createdAt;
}
