package com.ctorres.pokequiz.infrastructure.config.resilience;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "pokequiz.resilience4j")
public record ResilienceProperties(
        CircuitBreakerProperties circuitBreaker,
        RateLimiterProperties rateLimiter
) {
    public record CircuitBreakerProperties(
            int slidingWindowSize,
            int minimumNumberOfCalls,
            int failureRateThreshold,
            Duration waitDurationInOpenState,
            int permittedNumberOfCallsInHalfOpenState
    ) {}

    public record RateLimiterProperties(
            Duration timeoutDuration,
            int limitForPeriod,
            Duration limitRefreshPeriod
    ) {}
}