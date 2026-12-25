package com.example.mall.controller;

import com.example.mall.common.Result;
import com.example.mall.dto.CheckoutRequest;
import com.example.mall.dto.OrderDetail;
import com.example.mall.entity.Order;
import com.example.mall.service.CheckoutService;
import com.example.mall.service.OrderService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService service;
    private final CheckoutService checkout;

    public OrderController(OrderService service, CheckoutService checkout) {
        this.checkout = checkout;
        this.service = service;
    }

    @PostMapping("/create")
    public Result<Order> create(@RequestAttribute long userId, @RequestBody CheckoutRequest input) {
        return Result.ok(checkout.create(userId, input));
    }

    @GetMapping
    public Result<List<Order>> list(@RequestAttribute long userId) {
        return Result.ok(service.list(userId));
    }

    @PostMapping("/{id}/{action:pay|receive|complete|cancel}")
    public Result<Order> advance(@RequestAttribute long userId, @PathVariable long id, @PathVariable String action) {
        return Result.ok(service.advance(userId, id, action));
    }

    @PostMapping("/{id}/refund")
    public Result<Order> refund(@RequestAttribute long userId, @PathVariable long id, @RequestParam String reason) {
        return Result.ok(service.refund(userId, id, reason));
    }

    @GetMapping("/{id}")
    public Result<OrderDetail> detail(@RequestAttribute long userId, @PathVariable long id) {
        return Result.ok(service.detail(userId, id));
    }
}
