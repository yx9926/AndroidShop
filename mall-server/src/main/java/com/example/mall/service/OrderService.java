package com.example.mall.service;

import com.example.mall.dto.OrderDetail;
import com.example.mall.entity.Order;
import com.example.mall.repository.OrderItemRepository;
import com.example.mall.repository.OrderRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class OrderService {
    private final OrderRepository orders;
    private final OrderItemRepository items;

    public OrderService(OrderRepository orders, OrderItemRepository items) {
        this.orders = orders;
        this.items = items;
    }

    public List<Order> list(long userId) {
        return orders.findByUserIdOrderByCreatedAtDescIdDesc(userId);
    }

    public OrderDetail detail(long userId, long id) {
        Order order = orders.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new OrderDetail(order, items.findByOrderIdOrderById(id));
    }
}
