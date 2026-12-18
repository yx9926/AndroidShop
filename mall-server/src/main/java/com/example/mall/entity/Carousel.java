package com.example.mall.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "home_carousel")
public class Carousel {
    @Id
    public Long id;
    @Column(nullable = false)
    public boolean enabled;
}
