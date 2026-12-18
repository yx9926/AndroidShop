package com.example.mall.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public String name;

    @Column(nullable = false)
    public String category;

    @Column(nullable = false)
    public String description;

    @Column(nullable = false)
    public String cover;

    @Column(length=1024)
    public String gallery;

    @Column(nullable = false, precision = 12, scale = 2)
    public BigDecimal price;

    @Column(nullable = false, precision = 12, scale = 2)
    public BigDecimal originalPrice;

    @Column(nullable = false)
    public int stock;

    @Column(nullable = false)
    public int sales;

    @Column(nullable = false, columnDefinition = "boolean default false")
    public boolean published;
}
