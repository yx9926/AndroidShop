package com.example.mall.dto;

import java.time.OffsetDateTime;
import org.springframework.format.annotation.DateTimeFormat;

public record CarouselForm(Long productId, Integer sortOrder, Boolean enabled,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime startsAt,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime endsAt) {}
