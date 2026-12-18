package com.example.mall.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CarouselConfig {
    @Bean
    Clock carouselClock() { return Clock.systemUTC(); }
}
