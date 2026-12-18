package com.example.mall.repository;

import com.example.mall.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    List<OrderItem> findByOrderIdOrderById(Long orderId);
    @org.springframework.data.jpa.repository.Query("""
        select coalesce(sum(i.quantity), 0) from OrderItem i, Order o
        where i.orderId = o.id and i.productId = :productId and o.closedAt is null
        """)
    long outstandingQuantity(long productId);
    boolean existsByCover(String cover);
}
