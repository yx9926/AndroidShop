package com.example.mall.config;

import com.example.mall.security.AdminInterceptor;
import com.example.mall.security.AuthInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;

@Configuration
public class CorsConfig implements WebMvcConfigurer {
    private final AuthInterceptor auth;
    private final AdminInterceptor admin;

    public CorsConfig(AuthInterceptor auth, AdminInterceptor admin) {
        this.admin = admin;
        this.auth = auth;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(admin).addPathPatterns("/api/admin/**");
        registry.addInterceptor(auth).addPathPatterns("/api/member/**", "/api/cart/**", "/api/orders/**", "/api/auth/logout");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**").allowedOriginPatterns("http://localhost:[*]", "http://127.0.0.1:[*]")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH");
    }
}
