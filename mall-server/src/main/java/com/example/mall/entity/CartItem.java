package com.example.mall.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "cart_items", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "product_id"}))
public class CartItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, name = "user_id")
    public Long userId;

    @Column(nullable = false, name = "product_id")
    public Long productId;

    @Column(nullable = false)
    public int quantity;

    @Column(nullable = false)
    public boolean checked = true;
}
