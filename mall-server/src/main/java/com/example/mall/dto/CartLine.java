package com.example.mall.dto;

import com.example.mall.entity.CartItem;
import com.example.mall.entity.Product;
import java.math.BigDecimal;

public record CartLine(Long id, Long productId, int quantity, boolean checked, String name,
                   BigDecimal price, int stock, String cover, boolean published) {
    public CartLine(CartItem item, Product p) {
        this(item.id, item.productId, item.quantity, item.checked, p.name, p.price, p.stock, p.cover, p.published);
    }
}
