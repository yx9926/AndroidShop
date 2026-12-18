package com.example.mall.dto;

import com.example.mall.entity.Product;
import java.time.Instant;
import java.util.List;

public record CarouselView(boolean enabled, long serverTime, Display preview, List<Row> items) {
    public record Display(String mode, List<Long> productIds) {}
    public record Row(long id, long revision, long productId, int sortOrder, boolean enabled, Instant startsAt,
                      Instant endsAt, Product product, boolean available, String status) {}
}
