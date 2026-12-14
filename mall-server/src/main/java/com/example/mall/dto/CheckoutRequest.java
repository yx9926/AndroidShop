package com.example.mall.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.util.List;

public record CheckoutRequest(String requestId, List<Long> cartItemIds, Long productId, Integer quantity,
                         String receiver, String phone, String address,
                              @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal expectedTotal) {}
