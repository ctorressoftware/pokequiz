package com.ctorres.pokequiz.infrastructure.observability.adapter;

import com.ctorres.pokequiz.application.port.out.MetricManager;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.function.DoubleSupplier;

@Component
public class MicrometerMetricManager implements MetricManager {

    private final MeterRegistry registry;

    public MicrometerMetricManager(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void increment(String name, Map<String, String> tags) {
        registry.counter(name, toTags(tags)).increment();
    }

    @Override
    public void recordTime(
            String name,
            Duration duration,
            Map<String, String> tags) {
        registry.timer(name, toTags(tags)).record(duration);
    }

    @Override
    public void recordValue(
            String name,
            double value,
            Map<String, String> tags) {
        registry.summary(name, toTags(tags)).record(value);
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
