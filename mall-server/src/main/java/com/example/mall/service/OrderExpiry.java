package com.example.mall.service;

import com.example.mall.entity.Order;
import com.example.mall.repository.OrderRepository;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;

@Component
@EnableScheduling
public class OrderExpiry {
    private final OrderRepository orders;
    private final OrderService service;

    public OrderExpiry(OrderRepository orders, OrderService service) {
        this.orders = orders;
        this.service = service;
    }

    @Scheduled(fixedDelay=30000, initialDelay=10000)
    public void run() {
        for (long id : orders.overdue(Order.Status.待付款, LocalDateTime.now().minusMinutes(30),
                org.springframework.data.domain.PageRequest.of(0, 100))) {
            try { service.expire(id); }
            catch (RuntimeException e) { org.slf4j.LoggerFactory.getLogger(getClass()).warn("关闭超时订单失败 {}", id, e); }
        }
    }
}
