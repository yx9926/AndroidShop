package com.example.mall.controller;

import com.example.mall.common.Result;
import com.example.mall.entity.Product;
import com.example.mall.service.ProductService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    public Result<List<Product>> list(@RequestParam(defaultValue = "") String category,
                                      @RequestParam(defaultValue = "") String keyword) {
        return Result.ok(service.list(category, keyword));
    }

    @GetMapping("/{id}")
    public Result<Product> detail(@PathVariable long id) {
        return Result.ok(service.detail(id));
    }
}
