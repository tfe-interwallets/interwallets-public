package com.interwallets.consent.api.health;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Readiness probe that also proves method security and JWT propagation are wired.
 */
@RestController
public class HealthSecuredController {

    @GetMapping("/health-secured")
    @PreAuthorize("hasAnyRole('wallet-user', 'wallet-viewer', 'platform-admin')")
    public Map<String, Object> healthSecured(@AuthenticationPrincipal Jwt jwt) {
        return Map.of(
                "status", "ok",
                "service", "consent-service",
                "userId", jwt.getSubject());
    }
}
