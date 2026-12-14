package com.example.mall.controller;

import com.example.mall.common.Result;
import com.example.mall.dto.Credentials;
import com.example.mall.dto.LoginResponse;
import com.example.mall.service.AuthService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/register")
    public Result<Long> register(@RequestBody Credentials input) {
        return Result.ok(service.register(input));
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@RequestBody Credentials input) {
        return Result.ok(service.login(input));
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestAttribute String token) {
        service.logout(token);
        return Result.ok(null);
    }
}
