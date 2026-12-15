package com.interwallets.gateway.api;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Gateway's own {@code /health-secured} probe (A-15 P6 #19).
 *
 * <p>The shared probe lives in common-security ({@link com.interwallets.common.security.HealthSecuredEndpointAutoConfiguration}),
 * but it returns a plain {@link Map}: on the reactive stack a {@code @PreAuthorize} method must return a
 * {@link org.reactivestreams.Publisher}, otherwise Spring Security cannot bind the Reactor context and answers 500.
 * The gateway is the only reactive service, so it disables the shared probe
 * ({@code app.health-secured.enabled=false}) and keeps this one, which returns {@link Mono}.</p>
 */
@RestController
public class HealthSecuredController {

    @GetMapping("/health-secured")
    @PreAuthorize("hasAnyRole('wallet-user', 'wallet-viewer', 'platform-admin')")
    public Mono<Map<String, Object>> healthSecured(@AuthenticationPrincipal Jwt jwt) {
        return Mono.just(Map.of(
                "status", "ok",
                "service", "api-gateway",
                "userId", jwt.getSubject()));
    }
}
