package com.example.mall.controller;

import com.example.mall.entity.ProductImage;
import com.example.mall.service.ProductService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class CoverController {
    private final ProductService catalog;

    public CoverController(ProductService catalog) {
        this.catalog = catalog;
    }

    @GetMapping(ProductService.COVER_PATH + "{id}")
    public ResponseEntity<byte[]> image(@PathVariable String id) {
        ProductImage image = catalog.cover(id);
        return ResponseEntity.ok().header("X-Content-Type-Options", "nosniff")
                .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofHours(1)))
                .contentType(MediaType.parseMediaType(image.mediaType)).body(image.content);
    }
}
