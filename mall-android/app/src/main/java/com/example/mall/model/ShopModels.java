package com.example.mall.model;

import java.math.BigDecimal;
import java.util.List;

public final class ShopModels {
    public static class Credentials {
        public final String username, password;
        public Credentials(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }

    public static class Login {
        public long userId;
        public String token, username;
    }

    public static class CartChange {
        public Long productId;
        public Integer quantity;
        public Boolean checked;
    }

    public static class Line {
        public long id, productId;
        public int quantity, stock;
        public String name, cover;
        public BigDecimal price;
        public boolean checked, published;
    }

    public static class Submit {
        public String requestId, receiver, phone, address;
        public BigDecimal expectedTotal;
        public List<Long> cartItemIds;
        public Long productId;
        public Integer quantity;
    }

    public static class Order {
        public long id, userId;
        public String orderNo, receiver, phone, address, createdAt;
        public BigDecimal total;
        public List<OrderItem> items;
    }

    public static class OrderItem {
        public long id, orderId, productId;
        public String name, cover;
        public int quantity;
        public BigDecimal price;
    }
}
