package com.example.mall.service;

import com.example.mall.dto.Credentials;
import com.example.mall.dto.LoginResponse;
import com.example.mall.entity.User;
import com.example.mall.repository.UserRepository;
import com.example.mall.security.TokenManager;
import java.nio.charset.StandardCharsets;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private final UserRepository users;
    private final TokenManager tokens;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    private final MemberService members;

    public AuthService(UserRepository users, TokenManager tokens, MemberService members) {
        this.members = members;
        this.users = users;
        this.tokens = tokens;
    }

    @org.springframework.transaction.annotation.Transactional
    public Long register(Credentials input) {
        if (input.username() == null || input.username().isBlank() || input.username().strip().length() > 40
                || input.password() == null || input.password().isBlank() || input.password().length() < 6
                || input.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "用户名为 1 至 40 字，密码至少 6 位且不超过 72 字节");
        }
        User user = new User();
        user.username = input.username().strip();
        user.passwordHash = encoder.encode(input.password());
        try {
            users.saveAndFlush(user);
            members.welcome(user.id);
            return user.id;
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "用户名已存在");
        }
    }

    public LoginResponse login(Credentials input) {
        User user = users.findByUsername(input.username() == null ? "" : input.username().strip()).orElse(null);
        if (user == null || input.password() == null || input.password().getBytes(StandardCharsets.UTF_8).length > 72
                || !encoder.matches(input.password(), user.passwordHash)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        return new LoginResponse(tokens.issue(user.id), user.id, user.username);
    }

    public void logout(String token) {
        tokens.revoke(token);
    }
}
