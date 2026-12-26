package com.ctorres.pokequiz.infrastructure.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.HttpClientErrorException;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
@ConfigurationProperties(prefix = "resilience4j")
@EnableConfigurationProperties(ResilienceConfig.class)
public record ResilienceConfig(
        int limitForPeriod,
        Duration limitRefreshPeriod,
        Duration timeoutDuration
) {
    @Bean
    public CircuitBreaker pokeApiCircuitBreaker() {
        var config = CircuitBreakerConfig.custom()
                .slidingWindowType(
                        CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(20)
                .minimumNumberOfCalls(10)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(60))
                .permittedNumberOfCallsInHalfOpenState(3)
                .ignoreExceptions(HttpClientErrorException.class)
                .build();

        return CircuitBreaker.of("pokeapi", config);
    }

    @Bean
    public RateLimiter pokeApiRateLimiter() {

        var config = RateLimiterConfig.custom()
                .limitForPeriod(20)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ZERO)
                .build();

        return RateLimiter.of("pokeapi", config);
    }
}
