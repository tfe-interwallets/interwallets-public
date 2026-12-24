package com.interwallets.gateway.api;

import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Circuit-breaker fallback. Returns 503 without leaking downstream details.
 *
 * <p>The gateway forwards here with the method of the original request, so reads and writes must both be mapped:
 * a missing method would turn the 503 into a 405.</p>
 */
@RestController
public class FallbackController {

    @RequestMapping(path = "/fallback", method = {RequestMethod.GET, RequestMethod.HEAD, RequestMethod.OPTIONS})
    public Mono<ResponseEntity<Map<String, Object>>> readFallback() {
        return serviceUnavailable();
    }

    @RequestMapping(
            path = "/fallback",
            method = {RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE})
    public Mono<ResponseEntity<Map<String, Object>>> writeFallback() {
        return serviceUnavailable();
    }

    private static Mono<ResponseEntity<Map<String, Object>>> serviceUnavailable() {
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "status", HttpStatus.SERVICE_UNAVAILABLE.value(),
                "error", "service_unavailable",
                "timestamp", Instant.now().toString())));
    }
}
