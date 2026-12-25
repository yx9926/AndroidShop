package com.example.mall.controller;

import com.example.mall.common.Result;
import com.example.mall.entity.Order;
import com.example.mall.service.OrderService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/orders")
public class AdminOrderController {
    private final OrderService service;

    public AdminOrderController(OrderService service) { this.service = service; }

    @GetMapping
    public Result<List<Order>> list() { return Result.ok(service.all()); }

    @PostMapping("/{id}/ship")
    public Result<Order> ship(@PathVariable long id) { return Result.ok(service.ship(id)); }

    @PostMapping("/{id}/refund")
    public Result<Order> audit(@PathVariable long id, @RequestParam boolean approve) {
        return Result.ok(service.audit(id, approve));
    }
}
