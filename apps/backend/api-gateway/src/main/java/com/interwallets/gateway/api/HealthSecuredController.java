package com.interwallets.gateway.api;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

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
