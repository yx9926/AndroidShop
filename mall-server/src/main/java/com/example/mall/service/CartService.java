package com.example.mall.service;

import com.example.mall.dto.AddCartRequest;
import com.example.mall.dto.CartLine;
import com.example.mall.dto.UpdateCartRequest;
import com.example.mall.entity.CartItem;
import com.example.mall.entity.Product;
import com.example.mall.repository.CartItemRepository;
import com.example.mall.repository.ProductRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static com.example.mall.service.PurchaseGuard.invalid;

@Service
public class CartService {
    private final CartItemRepository cart;
    private final ProductRepository products;
    private final PurchaseGuard guard;

    public CartService(CartItemRepository cart, ProductRepository products, PurchaseGuard guard) {
        this.cart = cart;
        this.products = products;
        this.guard = guard;
    }

    @Transactional(readOnly = true)
    public List<CartLine> list(long userId) {
        List<CartItem> items = cart.findByUserIdOrderByIdDesc(userId);
        Map<Long, Product> catalog = products.findAllById(items.stream().map(i -> i.productId).toList())
                .stream().collect(Collectors.toMap(p -> p.id, p -> p));
        return items.stream().map(i -> new CartLine(i, catalog.get(i.productId))).toList();
    }

    @Transactional
    public CartLine add(long userId, AddCartRequest input) {
        if (input.quantity() == null || input.quantity() <= 0) throw invalid("请输入正整数数量");
        guard.lockUser(userId);
        Product product = guard.lockProduct(input.productId());
        CartItem item = cart.findByUserIdAndProductId(userId, product.id).orElseGet(CartItem::new);
        item.userId = userId;
        item.productId = product.id;
        item.quantity = guard.quantity(product, (long) item.quantity + input.quantity());
        item.checked = true;
        return new CartLine(cart.save(item), product);
    }

    private CartItem owned(long id, long userId) {
        guard.lockUser(userId);
        return cart.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public CartLine update(long userId, long id, UpdateCartRequest input) {
        if (input.quantity() == null && input.checked() == null) throw invalid("请指定数量或勾选状态");
        CartItem item = owned(id, userId);
        Product product = guard.lockProduct(item.productId);
        if (input.quantity() != null || Boolean.TRUE.equals(input.checked())) {
            item.quantity = guard.quantity(product, input.quantity() == null ? item.quantity : input.quantity());
        }
        if (input.checked() != null) item.checked = input.checked();
        return new CartLine(item, product);
    }

    @Transactional
    public void delete(long userId, long id) {
        cart.delete(owned(id, userId));
    }
}
