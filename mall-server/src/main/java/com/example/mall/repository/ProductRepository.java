package com.example.mall.repository;

import com.example.mall.entity.Product;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Product> findLockedById(Long id);
    Optional<Product> findByIdAndPublishedTrue(Long id);
    List<Product> findByPublishedTrueAndNameContainingIgnoreCaseOrderById(String keyword);
    List<Product> findByPublishedTrueAndCategoryAndNameContainingIgnoreCaseOrderById(String category, String keyword);
}
