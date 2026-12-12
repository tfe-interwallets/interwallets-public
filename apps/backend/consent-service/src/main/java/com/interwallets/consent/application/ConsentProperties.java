package com.interwallets.consent.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings under {@code app.consent}, checked when the service starts: an invalid value fails the startup
 * instead of the first request. A missing value takes the default.
 *
 * <p>{@code app.consent.mock-enabled} is not here on purpose: it is the condition that switches the in-memory mock
 * on or off ({@code @ConditionalOnProperty}), not a value the code reads.</p>
 *
 * @param ttl validity of each consent (ISO-8601, {@code CONSENT_TTL}); 90 days is provisional (RF-05)
 */
@ConfigurationProperties("app.consent")
public record ConsentProperties(@DefaultValue("P90D") Duration ttl) {

    public ConsentProperties {
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("app.consent.ttl must be positive, got " + ttl);
        }
    }
}
