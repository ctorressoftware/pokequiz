package com.ctorres.pokequiz.infrastructure.config.resilience;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.HttpClientErrorException;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ResilienceProperties.class)
public record ResilienceConfig(ResilienceProperties props) {

    @Bean
    public CircuitBreaker pokeApiCircuitBreaker() {
        var config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(props.circuitBreaker().slidingWindowSize())
                .minimumNumberOfCalls(props.circuitBreaker().minimumNumberOfCalls())
                .failureRateThreshold(props.circuitBreaker().failureRateThreshold())
                .waitDurationInOpenState(props.circuitBreaker().waitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(props.circuitBreaker().permittedNumberOfCallsInHalfOpenState())
                .ignoreExceptions(HttpClientErrorException.class)
                .build();

        return CircuitBreaker.of("pokeapi", config);
    }

    @Bean
    public RateLimiter pokeApiRateLimiter() {
        var config = RateLimiterConfig.custom()
                .limitForPeriod(props.rateLimiter().limitForPeriod())
                .limitRefreshPeriod(props.rateLimiter().limitRefreshPeriod())
                .timeoutDuration(props.rateLimiter().timeoutDuration())
                .build();

        return RateLimiter.of("pokeapi", config);
    }
}
