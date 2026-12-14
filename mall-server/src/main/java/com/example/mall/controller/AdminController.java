package com.example.mall.controller;

import com.example.mall.common.Result;
import com.example.mall.dto.ProductForm;
import com.example.mall.entity.Product;
import com.example.mall.service.ProductAdminService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/products")
public class AdminController {
    private final ProductAdminService service;

    public AdminController(ProductAdminService service) {
        this.service = service;
    }

    @GetMapping
    public Result<List<Product>> all() {
        return Result.ok(service.all());
    }

    @PatchMapping("/{id}/publication")
    public Result<Product> publish(@PathVariable long id, @RequestParam boolean published) {
        return Result.ok(service.publish(id, published));
    }

    @PostMapping({"", "/{id}"})
    public Result<Product> save(@PathVariable(required = false) Long id, @ModelAttribute ProductForm form) {
        return Result.ok(service.save(id, form));
    }
}
