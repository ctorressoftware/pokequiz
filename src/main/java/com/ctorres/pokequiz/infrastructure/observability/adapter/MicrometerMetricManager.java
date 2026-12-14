package com.ctorres.pokequiz.infrastructure.observability.adapter;

import com.ctorres.pokequiz.application.port.out.MetricManager;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.function.DoubleSupplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class MicrometerMetricManager implements MetricManager {

    private final MeterRegistry registry;
    private static final Logger log =
            LoggerFactory.getLogger(MicrometerMetricManager.class);

    public MicrometerMetricManager(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void increment(String name, Map<String, String> tags) {
        executeSafely(() -> registry
                .counter(name, toTags(tags))
                .increment()
        );
    }

    @Override
    public void recordTime(
            String name,
            Duration duration,
            Map<String, String> tags
    ) {
        executeSafely(() -> registry
                .timer(name, toTags(tags))
                .record(duration)
        );
    }

    @Override
    public void recordValue(
            String name,
            double value,
            Map<String, String> tags
    ) {
        executeSafely(() -> registry
                .summary(name, toTags(tags))
                .record(value)
        );
    }

    @Override
    public void incrementAfterCommit(String name, Map<String, String> tags) {

        executeSafely(() -> {
            var immutableTags = Map.copyOf(tags);
            executeAfterCommit(() -> increment(name, immutableTags));
        });
    }

    @Override
    public void recordValueAfterCommit(String name, double value, Map<String, String> tags) {

        executeSafely(() -> {
            var immutableTags = Map.copyOf(tags);
            executeAfterCommit(() -> recordValue(name, value, immutableTags));
        });
    }

    private void executeAfterCommit(Runnable action) {

        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            action.run();
            return;
        }

        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            log.warn("Transaction synchronization is unavailable");
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        executeSafely(action);
                    }
                }
        );
    }

    private void executeSafely(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            log.warn("Failed to record metric", e);
        }
    }

    @Override
    public void registerGauge(
            String name,
            DoubleSupplier supplier,
            Map<String, String> tags) {
        Gauge.builder(name, supplier, DoubleSupplier::getAsDouble)
                .tags(toTags(tags))
                .strongReference(true)
                .register(registry);
    }

    private Iterable<Tag> toTags(Map<String, String> tags) {
        return tags.entrySet().stream()
                .map(e -> Tag.of(e.getKey(), e.getValue()))
                .toList();
    }
}
