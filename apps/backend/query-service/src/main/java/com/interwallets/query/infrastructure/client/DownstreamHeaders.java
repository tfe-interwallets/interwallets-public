package com.interwallets.query.infrastructure.client;

import com.interwallets.query.application.CallContext;
import org.springframework.http.HttpHeaders;

/** Headers relayed on every downstream call: the user's token and the correlation id of the incoming request. */
final class DownstreamHeaders {

    static final String CORRELATION_ID = "X-Correlation-Id";

    private DownstreamHeaders() {
    }

    static void relay(HttpHeaders headers, CallContext context) {
        headers.setBearerAuth(context.bearerToken());
        if (context.correlationId() != null && !context.correlationId().isBlank()) {
            headers.set(CORRELATION_ID, context.correlationId());
        }
    }
}
