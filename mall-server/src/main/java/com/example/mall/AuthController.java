package com.example.mall;

import java.nio.charset.StandardCharsets;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserRepository users;
    private final TokenManager tokens;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthController(UserRepository users, TokenManager tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    public record Credentials(String username, String password) {}
    public record Login(String token, Long userId, String username) {}

    @PostMapping("/register")
    public Result<Long> register(@RequestBody Credentials input) {
        if (input.username() == null || input.username().isBlank() || input.username().strip().length() > 40
                || input.password() == null || input.password().isBlank() || input.password().length() < 6
                || input.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "用户名为 1 至 40 字，密码至少 6 位且不超过 72 字节");
        }
        User user = new User();
        user.username = input.username().strip();
        user.passwordHash = encoder.encode(input.password());
        try {
            return Result.ok(users.saveAndFlush(user).id);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "用户名已存在");
        }
    }

    @PostMapping("/login")
    public Result<Login> login(@RequestBody Credentials input) {
        User user = users.findByUsername(input.username() == null ? "" : input.username().strip()).orElse(null);
        if (user == null || input.password() == null || input.password().getBytes(StandardCharsets.UTF_8).length > 72
                || !encoder.matches(input.password(), user.passwordHash)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        return Result.ok(new Login(tokens.issue(user.id), user.id, user.username));
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestAttribute String token) {
        tokens.revoke(token);
        return Result.ok(null);
    }
}
