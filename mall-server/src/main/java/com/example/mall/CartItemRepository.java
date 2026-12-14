package com.example.mall;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    java.util.List<CartItem> findByUserIdOrderByIdDesc(Long userId);
    java.util.Optional<CartItem> findByIdAndUserId(Long id, Long userId);
    java.util.Optional<CartItem> findByUserIdAndProductId(Long userId, Long productId);
    java.util.List<CartItem> findByUserIdAndIdInOrderByProductId(Long userId, java.util.List<Long> ids);
}
