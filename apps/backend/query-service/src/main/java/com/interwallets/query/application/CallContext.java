package com.interwallets.query.application;

/**
 * What a downstream call relays from the incoming request. Captured on the request thread before the reads fan out
 * to virtual threads, because the security context and the request attributes do not follow them.
 *
 * @param bearerToken   the user's access token (consent-service and integration-service authorise with it)
 * @param correlationId the incoming {@code X-Correlation-Id}, or {@code null}
 */
public record CallContext(String bearerToken, String correlationId) {
}
