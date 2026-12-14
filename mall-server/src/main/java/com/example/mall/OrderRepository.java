package com.example.mall;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
    java.util.List<Order> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
    java.util.Optional<Order> findByIdAndUserId(Long id, Long userId);
    java.util.Optional<Order> findByUserIdAndRequestId(Long userId, String requestId);
}
