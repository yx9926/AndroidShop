package com.example.mall.repository;

import com.example.mall.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findLockedById(Long id);
    @org.springframework.data.jpa.repository.Query("select o.id from Order o where o.status = :status and o.createdAt <= :cutoff order by o.id")
    List<Long> overdue(Order.Status status, java.time.LocalDateTime cutoff, org.springframework.data.domain.Pageable page);
    List<Order> findAllByOrderByCreatedAtDescIdDesc();
    Optional<Order> findByIdAndUserId(Long id, Long userId);
    Optional<Order> findByUserIdAndRequestId(Long userId, String requestId);
}
