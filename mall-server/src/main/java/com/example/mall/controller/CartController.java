package com.example.mall.controller;

import com.example.mall.common.Result;
import com.example.mall.dto.AddCartRequest;
import com.example.mall.dto.CartLine;
import com.example.mall.dto.UpdateCartRequest;
import com.example.mall.service.CartService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
public class CartController {
    private final CartService service;

    public CartController(CartService service) {
        this.service = service;
    }

    @GetMapping
    public Result<List<CartLine>> list(@RequestAttribute long userId) {
        return Result.ok(service.list(userId));
    }

    @PostMapping("/add")
    public Result<CartLine> add(@RequestAttribute long userId, @RequestBody AddCartRequest input) {
        return Result.ok(service.add(userId, input));
    }

    @PutMapping("/{id}")
    public Result<CartLine> update(@RequestAttribute long userId, @PathVariable long id, @RequestBody UpdateCartRequest input) {
        return Result.ok(service.update(userId, id, input));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@RequestAttribute long userId, @PathVariable long id) {
        service.delete(userId, id);
        return Result.ok(null);
    }
}
