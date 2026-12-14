package com.example.mall.security;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TokenManager {
    private record Session(long userId, Instant expires) {}
    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final long lifetime;

    public TokenManager(@Value("${mall.token-seconds:86400}") long lifetime) {
        this.lifetime = lifetime;
    }

    public String issue(long userId) {
        Instant now = Instant.now();
        sessions.values().removeIf(s -> !s.expires().isAfter(now));
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token, new Session(userId, now.plusSeconds(lifetime)));
        return token;
    }

    public Long resolve(String token) {
        Session session = sessions.get(token);
        if (session == null) return null;
        if (session.expires().isAfter(Instant.now())) return session.userId();
        sessions.remove(token, session);
        return null;
    }

    public void revoke(String token) {
        sessions.remove(token);
    }
}
