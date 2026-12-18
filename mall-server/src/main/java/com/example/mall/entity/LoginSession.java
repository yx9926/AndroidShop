package com.example.mall.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "login_sessions", indexes = @Index(name = "idx_session_expiry", columnList = "expires_at"))
public class LoginSession {
    @Id
    @Column(length = 64)
    public String digest;
    @Column(nullable = false)
    public long userId;
    @Column(name = "expires_at", nullable = false)
    public long expiresAt;
}
