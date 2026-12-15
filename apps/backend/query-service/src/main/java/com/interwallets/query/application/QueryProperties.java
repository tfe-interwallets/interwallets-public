package com.interwallets.query.application;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.query.*}.
 *
 * @param mockEnabled    ⚠️ MOCK switch: true = in-memory data; false = consent-service + integration-service
 * @param staleAfter     RF-16: a balance older than this is marked stale ([?] D-03, provisional)
 * @param budget         total time of one query; what has not arrived by then is unavailable. Below the 5 s circuit
 *                       breaker of the api-gateway and the 10 s of the BFF
 * @param consentUrl     consent-service, resolved by the load balancer (Eureka)
 * @param integrationUrl integration-service, resolved by the load balancer (Eureka)
 * @param maxMovements   hard cap of the consolidated movement view (BP-05); newest are kept. Not a page size
 */
@ConfigurationProperties("app.query")
public record QueryProperties(
        boolean mockEnabled,
        Duration staleAfter,
        Duration budget,
        URI consentUrl,
        URI integrationUrl,
        int maxMovements) {

    public QueryProperties {
        staleAfter = staleAfter == null ? Duration.ofHours(24) : staleAfter;
        budget = budget == null ? Duration.ofMillis(3500) : budget;
        consentUrl = consentUrl == null ? URI.create("http://consent-service") : consentUrl;
        integrationUrl = integrationUrl == null ? URI.create("http://integration-service") : integrationUrl;
        maxMovements = maxMovements <= 0 ? 2000 : maxMovements;
    }
}
