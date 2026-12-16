package com.interwallets.transfer.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.transfer.verification")
public record VerificationPolicy(
        @DefaultValue("10s") Duration initialDelay,
        @DefaultValue("30m") Duration maxDelay,
        @DefaultValue("1m") Duration lease,
        @DefaultValue("50") int batchSize) {

    public VerificationPolicy {
        if (initialDelay.toMillis() < 1 || maxDelay.compareTo(initialDelay) < 0
                || lease.toMillis() < 1 || batchSize < 1) {
            throw new IllegalArgumentException("Invalid transfer verification policy");
        }
    }

    public Duration delay(int attempts) {
        Duration delay = initialDelay;
        for (int i = 0; i < attempts && delay.compareTo(maxDelay) < 0; i++) {
            if (delay.compareTo(maxDelay.dividedBy(2)) > 0) {
                return maxDelay;
            }
            delay = delay.multipliedBy(2);
        }
        return delay;
    }
}
