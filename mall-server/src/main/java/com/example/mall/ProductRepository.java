package com.example.mall;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByNameContainingIgnoreCaseOrderById(String keyword);
    List<Product> findByCategoryAndNameContainingIgnoreCaseOrderById(String category, String keyword);
}
