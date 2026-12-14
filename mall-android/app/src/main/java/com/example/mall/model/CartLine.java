package com.example.mall.model;

import java.math.BigDecimal;

public class CartLine {
    public long id, productId;
    public int quantity, stock;
    public String name, cover;
    public BigDecimal price;
    public boolean checked, published;

    public boolean available() {
        return published && stock >= quantity && quantity > 0;
    }
}
