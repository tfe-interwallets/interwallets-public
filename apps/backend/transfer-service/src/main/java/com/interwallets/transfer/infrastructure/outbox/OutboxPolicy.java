package com.interwallets.transfer.infrastructure.outbox;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.outbox")
public record OutboxPolicy(int batchSize, Duration lease, Duration initialDelay, Duration maxDelay) {

    public OutboxPolicy {
        if (batchSize < 1 || lease.toMillis() < 1 || initialDelay.toMillis() < 1 || maxDelay.compareTo(initialDelay) < 0) {
            throw new IllegalArgumentException("Invalid outbox delivery policy");
        }
    }

    Duration retryDelay(int failures) {
        Duration delay = initialDelay;
        for (int i = 0; i < failures; i++) {
            if (delay.compareTo(maxDelay.dividedBy(2)) > 0) {
                return maxDelay;
            }
            delay = delay.multipliedBy(2);
        }
        return delay;
    }
}
