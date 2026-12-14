package com.example.mall;

import java.util.List;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductRepository products;

    public ProductController(ProductRepository products) {
        this.products = products;
    }

    @GetMapping
    public Result<List<Product>> list(@RequestParam(defaultValue = "") String category,
                                      @RequestParam(defaultValue = "") String keyword) {
        return Result.ok(category.isBlank()
                ? products.findByPublishedTrueAndNameContainingIgnoreCaseOrderById(keyword.trim())
                : products.findByPublishedTrueAndCategoryAndNameContainingIgnoreCaseOrderById(category.trim(), keyword.trim()));
    }

    @GetMapping("/{id}")
    public Result<Product> detail(@PathVariable long id) {
        return Result.ok(products.findByIdAndPublishedTrue(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }
}
