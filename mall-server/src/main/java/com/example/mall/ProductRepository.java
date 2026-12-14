package com.example.mall;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    java.util.Optional<Product> findByIdAndPublishedTrue(Long id);
    List<Product> findByPublishedTrueAndNameContainingIgnoreCaseOrderById(String keyword);
    List<Product> findByPublishedTrueAndCategoryAndNameContainingIgnoreCaseOrderById(String category, String keyword);
}
