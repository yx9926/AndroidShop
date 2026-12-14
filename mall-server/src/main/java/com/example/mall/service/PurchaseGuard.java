package com.example.mall.service;

import com.example.mall.entity.Product;
import com.example.mall.repository.ProductRepository;
import com.example.mall.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class PurchaseGuard {
    private final UserRepository users;
    private final ProductRepository products;

    PurchaseGuard(UserRepository users, ProductRepository products) {
        this.users = users;
        this.products = products;
    }

    // 同一用户的购物车写入和结算先串行化，再按商品 ID 升序锁库存。
    void lockUser(long userId) {
        users.findLockedById(userId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户不存在，请重新登录"));
    }

    Product lockProduct(Long id) {
        if (id == null || id <= 0) throw invalid("请选择商品");
        return products.findLockedById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    int quantity(Product product, long value) {
        if (value <= 0) throw invalid("购买数量必须为正整数");
        if (!product.published) throw invalid(product.name + "已下架");
        if (value > product.stock) throw invalid(product.name + "库存不足");
        return (int) value;
    }

    static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
