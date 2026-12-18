package com.example.mall.dto;

import java.math.BigDecimal;
import org.springframework.web.multipart.MultipartFile;

public record ProductForm(String name, String category, String description, BigDecimal price,
                       BigDecimal originalPrice, Integer stock, Integer expectedStock, Boolean published, MultipartFile image) {}
