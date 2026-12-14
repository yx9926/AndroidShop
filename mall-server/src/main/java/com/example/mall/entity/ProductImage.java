package com.example.mall.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "product_images")
public class ProductImage {
    @Id
    public String id;
    @Lob
    public byte[] content;
    public String mediaType;
}
