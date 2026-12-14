package com.example.mall.dto;

import com.example.mall.entity.Order;
import com.example.mall.entity.OrderItem;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.List;

public record OrderDetail(@JsonUnwrapped Order order, List<OrderItem> items) {}
