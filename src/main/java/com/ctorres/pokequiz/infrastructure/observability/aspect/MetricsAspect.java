package com.ctorres.pokequiz.infrastructure.observability.aspect;

import com.ctorres.pokequiz.application.annotation.Measured;
import com.ctorres.pokequiz.application.port.out.MetricManager;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;

@Aspect
@Component
@Order(100)
public class MetricsAspect {

    private final MetricManager metricManager;

    public MetricsAspect(MetricManager metricManager) {
        this.metricManager = metricManager;
    }

    @Around("@annotation(measured)")
    public Object measure(
            ProceedingJoinPoint joinPoint,
            Measured measured
    ) throws Throwable {

        long start = System.nanoTime();
        String outcome = "success";

        try {
            return joinPoint.proceed();
        } catch (Throwable e) {
            outcome = "error";
            throw e;
        } finally {
            metricManager.recordTime(
                    measured.value(),
                    Duration.ofNanos(System.nanoTime() - start),
                    Map.of("outcome", outcome)
            );
        }
    }
}
