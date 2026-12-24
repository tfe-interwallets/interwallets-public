package com.interwallets.gateway.infrastructure.error;

import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponse;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

/**
 * Gateway errors (unknown path, no instance, timeouts…) as RFC 9457 {@code application/problem+json}, whatever the
 * {@code Accept} header. Boot's default handler renders an HTML page for browsers, which ZAP reports as 100001
 * (Unexpected Content-Type). Runs before it ({@code -1}).
 *
 * <p>The body only carries {@code type}, {@code title} and {@code status}: no message, path or stack trace.
 * 401/403 never get here: Spring Security answers them in its filter chain, with an empty body.</p>
 */
@Component
@Order(-2)
public class ProblemJsonErrorHandler implements WebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ProblemJsonErrorHandler.class);

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        ServerHttpResponse response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.error(ex);
        }
        HttpStatusCode status = HttpStatus.INTERNAL_SERVER_ERROR;
        if (ex instanceof ErrorResponse error) {
            status = error.getStatusCode();
            response.getHeaders().putAll(error.getHeaders());
        }
        if (status.is5xxServerError()) {
            log.error("Gateway error {} on {} {}", status.value(), exchange.getRequest().getMethod(),
                    exchange.getRequest().getPath().value(), ex);
        }
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        DataBuffer body = response.bufferFactory().wrap(json(status).getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(body));
    }

    /** Built by hand: every value comes from {@link HttpStatus}, never from the request. */
    private static String json(HttpStatusCode status) {
        HttpStatus known = HttpStatus.resolve(status.value());
        String title = known != null ? known.getReasonPhrase() : "Error";
        return "{\"type\":\"about:blank\",\"title\":\"" + title + "\",\"status\":" + status.value() + "}";
    }
}
