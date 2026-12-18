package com.example.mall.service;

import com.example.mall.entity.Product;
import com.example.mall.entity.ProductImage;
import com.example.mall.repository.ProductImageRepository;
import com.example.mall.repository.ProductRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ProductService {
    public static final String COVER_PATH = "/api/covers/";
    private final OssCovers oss;
    private final ProductRepository products;
    private final ProductImageRepository images;

    public ProductService(ProductRepository products, ProductImageRepository images, OssCovers oss) {
        this.oss = oss;
        this.images = images;
        this.products = products;
    }

    public List<Product> list(String category, String keyword) {
        return category.isBlank()
                ? products.findByPublishedTrueAndNameContainingIgnoreCaseOrderById(keyword.trim())
                : products.findByPublishedTrueAndCategoryAndNameContainingIgnoreCaseOrderById(category.trim(), keyword.trim());
    }

    public Product detail(long id) {
        return products.findByIdAndPublishedTrue(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public ProductImage cover(String id) {
        if (id.startsWith("oss-")) return oss.read(id);
        return images.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
