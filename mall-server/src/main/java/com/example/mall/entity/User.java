package com.example.mall.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, unique = true)
    public String username;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(nullable = false)
    public String passwordHash;
}
