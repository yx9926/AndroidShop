package com.example.mall;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    java.util.List<OrderItem> findByOrderIdOrderById(Long orderId);
    boolean existsByCover(String cover);
}
