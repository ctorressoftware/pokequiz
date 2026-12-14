package com.ctorres.pokequiz.application.port.out;

import java.time.Duration;
import java.util.Map;
import java.util.function.DoubleSupplier;

public interface MetricManager {
    void increment(String name, Map<String, String> tags);
    void incrementAfterCommit(String name, Map<String, String> tags);
    void recordTime(String name, Duration duration, Map<String, String> tags);
    void recordValue(String name, double value, Map<String, String> tags);
    void recordValueAfterCommit(String name, double value, Map<String, String> tags);
    void registerGauge(String name, DoubleSupplier supplier, Map<String, String> tags);
    // TODO: implement LongTaskTimer later
}