package com.example.mall.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "home_carousel_items")
public class CarouselItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Version
    @Column(nullable = false, columnDefinition = "bigint default 0")
    public long revision;
    @Column(nullable = false)
    public boolean enabled;
    @Column(nullable = false)
    public Long productId;
    @Column(nullable = false)
    public int sortOrder;
    public Long startsAt;
    public Long endsAt;
}
