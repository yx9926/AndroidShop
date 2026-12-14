package com.example.mall;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static com.example.mall.PurchaseGuard.invalid;

@RestController
@RequestMapping("/api/cart")
public class CartController {
    private final CartItemRepository cart;
    private final ProductRepository products;
    private final PurchaseGuard guard;

    public CartController(CartItemRepository cart, ProductRepository products, PurchaseGuard guard) {
        this.cart = cart;
        this.products = products;
        this.guard = guard;
    }

    public record Add(Long productId, Integer quantity) {}
    public record Update(Integer quantity, Boolean checked) {}
    public record Line(Long id, Long productId, int quantity, boolean checked, String name,
                       BigDecimal price, int stock, String cover, boolean published) {
        Line(CartItem item, Product p) {
            this(item.id, item.productId, item.quantity, item.checked, p.name, p.price, p.stock, p.cover, p.published);
        }
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Result<List<Line>> list(@RequestAttribute long userId) {
        List<CartItem> items = cart.findByUserIdOrderByIdDesc(userId);
        Map<Long, Product> catalog = products.findAllById(items.stream().map(i -> i.productId).toList())
                .stream().collect(Collectors.toMap(p -> p.id, p -> p));
        return Result.ok(items.stream().map(i -> new Line(i, catalog.get(i.productId))).toList());
    }

    @PostMapping("/add")
    @Transactional
    public Result<Line> add(@RequestAttribute long userId, @RequestBody Add input) {
        if (input.quantity() == null || input.quantity() <= 0) throw invalid("请输入正整数数量");
        guard.lockUser(userId);
        Product product = guard.lockProduct(input.productId());
        CartItem item = cart.findByUserIdAndProductId(userId, product.id).orElseGet(CartItem::new);
        item.userId = userId;
        item.productId = product.id;
        item.quantity = guard.quantity(product, (long) item.quantity + input.quantity());
        item.checked = true;
        return Result.ok(new Line(cart.save(item), product));
    }

    private CartItem owned(long id, long userId) {
        guard.lockUser(userId);
        return cart.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PutMapping("/{id}")
    @Transactional
    public Result<Line> update(@RequestAttribute long userId, @PathVariable long id, @RequestBody Update input) {
        if (input.quantity() == null && input.checked() == null) throw invalid("请指定数量或勾选状态");
        CartItem item = owned(id, userId);
        Product product = guard.lockProduct(item.productId);
        if (input.quantity() != null || Boolean.TRUE.equals(input.checked())) {
            item.quantity = guard.quantity(product, input.quantity() == null ? item.quantity : input.quantity());
        }
        if (input.checked() != null) item.checked = input.checked();
        return Result.ok(new Line(item, product));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Result<Void> delete(@RequestAttribute long userId, @PathVariable long id) {
        cart.delete(owned(id, userId));
        return Result.ok(null);
    }
}
