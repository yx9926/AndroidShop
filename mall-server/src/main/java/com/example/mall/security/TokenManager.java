package com.example.mall.security;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import com.example.mall.entity.LoginSession;
import com.example.mall.repository.LoginSessionRepository;
import org.springframework.transaction.annotation.Transactional;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TokenManager {
    private final LoginSessionRepository sessions;
    private final SecureRandom random = new SecureRandom();
    private final long lifetime;

    public TokenManager(LoginSessionRepository sessions, @Value("${mall.token-seconds:86400}") long lifetime) {
        this.sessions = sessions;
        this.lifetime = lifetime;
    }

    @Transactional
    public String issue(long userId) {
        Instant now = Instant.now();
        sessions.purge(now.toEpochMilli());
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        var session = new LoginSession();
        session.digest = digest(token);
        session.userId = userId;
        session.expiresAt = now.plusSeconds(lifetime).toEpochMilli();
        sessions.save(session);
        return token;
    }

    public Long resolve(String token) {
        if (token == null || token.length() != 43) return null;
        return sessions.findById(digest(token))
                .filter(session -> session.expiresAt > System.currentTimeMillis())
                .map(session -> session.userId).orElse(null);
    }

    public void revoke(String token) {
        sessions.deleteById(digest(token));
    }

    private static String digest(String token) {
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
