package com.ctorres.pokequiz.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Random;
import java.util.random.RandomGenerator;

@Configuration
public class RandomConfig {

    @Bean
    public Random random() {
        return Random.from(RandomGenerator.getDefault());
    }
}
