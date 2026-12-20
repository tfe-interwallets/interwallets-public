package com.interwallets.sima.infrastructure.control;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Mutable, in-memory fault-injection state for the simulator. */
@Component
public class SimControlState {

    private final AtomicLong latencyMs = new AtomicLong(0);
    private final AtomicReference<Double> failureRate = new AtomicReference<>(0.0);
    private final AtomicBoolean down = new AtomicBoolean(false);
    private final AtomicBoolean staleData = new AtomicBoolean(false);
    private final AtomicBoolean incomplete = new AtomicBoolean(false);
    private final ConcurrentHashMap<String, AtomicLong> requestCounts = new ConcurrentHashMap<>();

    public long getLatencyMs() {
        return latencyMs.get();
    }

    public void setLatencyMs(long latencyMs) {
        this.latencyMs.set(Math.max(0, latencyMs));
    }

    public double getFailureRate() {
        return failureRate.get();
    }

    public void setFailureRate(double failureRate) {
        this.failureRate.set(Math.clamp(failureRate, 0.0, 1.0));
    }

    public boolean isDown() {
        return down.get();
    }

    public void setDown(boolean down) {
        this.down.set(down);
    }

    public boolean isStaleData() {
        return staleData.get();
    }

    public void setStaleData(boolean staleData) {
        this.staleData.set(staleData);
    }

    public boolean isIncomplete() {
        return incomplete.get();
    }

    public void setIncomplete(boolean incomplete) {
        this.incomplete.set(incomplete);
    }

    public boolean shouldFail() {
        return ThreadLocalRandom.current().nextDouble() < failureRate.get();
    }

    public void recordRequest(String path) {
        requestCounts.computeIfAbsent(path, ignored -> new AtomicLong()).incrementAndGet();
        requestCounts.computeIfAbsent("__total__", ignored -> new AtomicLong()).incrementAndGet();
    }

    public Map<String, Long> requestCounts() {
        return requestCounts.entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, e -> e.getValue().get()));
    }

    public void reset() {
        latencyMs.set(0);
        failureRate.set(0.0);
        down.set(false);
        staleData.set(false);
        incomplete.set(false);
        requestCounts.clear();
    }
}
