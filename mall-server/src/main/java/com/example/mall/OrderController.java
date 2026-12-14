package com.example.mall;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderRepository orders;
    private final OrderItemRepository items;
    private final CheckoutService checkout;

    public OrderController(OrderRepository orders, OrderItemRepository items, CheckoutService checkout) {
        this.orders = orders;
        this.items = items;
        this.checkout = checkout;
    }

    public record Detail(@JsonUnwrapped Order order, List<OrderItem> items) {}

    @PostMapping("/create")
    public Result<Order> create(@RequestAttribute long userId, @RequestBody CheckoutService.Submit input) {
        return Result.ok(checkout.create(userId, input));
    }

    @GetMapping
    public Result<List<Order>> list(@RequestAttribute long userId) {
        return Result.ok(orders.findByUserIdOrderByCreatedAtDescIdDesc(userId));
    }

    @GetMapping("/{id}")
    public Result<Detail> detail(@RequestAttribute long userId, @PathVariable long id) {
        Order order = orders.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return Result.ok(new Detail(order, items.findByOrderIdOrderById(id)));
    }
}
