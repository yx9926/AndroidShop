package com.example.mall.repository;

import com.example.mall.entity.LoginSession;
import org.springframework.data.jpa.repository.*;

public interface LoginSessionRepository extends JpaRepository<LoginSession, String> {
    @org.springframework.transaction.annotation.Transactional
    @Modifying
    @Query("delete from LoginSession s where s.expiresAt <= :now")
    void purge(long now);
}
