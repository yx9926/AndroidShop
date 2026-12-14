package com.example.mall.bootstrap;

import com.example.mall.entity.User;
import com.example.mall.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "mall.seed", havingValue = "true")
public class DataInitializer implements CommandLineRunner {
    private final UserRepository users;

    public DataInitializer(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.count() == 0) {
            User user = new User();
            user.username = "admin";
            user.passwordHash = new BCryptPasswordEncoder().encode("123456");
            users.save(user);
        }
    }
}
