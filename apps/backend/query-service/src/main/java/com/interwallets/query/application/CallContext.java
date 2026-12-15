package com.interwallets.query.application;

/**
 * What a downstream call relays from the incoming request. Captured on the request thread before the reads fan out
 * to virtual threads, because the security context and the request attributes do not follow them.
 *
 * @param bearerToken   the user's access token (consent-service and integration-service authorise with it)
 * @param correlationId the incoming {@code X-Correlation-Id}, or {@code null}
 */
public record CallContext(String bearerToken, String correlationId) {

    /**
     * Set by the api-gateway ({@code CorrelationIdFilter}) and relayed to consent-service and integration-service.
     * Declared once here (BP-13) so the API and the HTTP adapters cannot drift apart.
     */
    public static final String CORRELATION_ID = "X-Correlation-Id";
}
