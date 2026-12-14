package com.example.mall;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class CoverController {
    private final ProductImageRepository images;

    public CoverController(ProductImageRepository images) {
        this.images = images;
    }

    @GetMapping(AdminController.PREFIX + "{id}")
    public ResponseEntity<byte[]> image(@PathVariable String id) {
        ProductImage image = images.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return ResponseEntity.ok().header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(image.mediaType)).body(image.content);
    }
}
