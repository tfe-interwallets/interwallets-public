package com.interwallets.integration.api;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthSecuredController {

    @GetMapping("/health-secured")
    @PreAuthorize("hasAnyRole('wallet-user', 'wallet-viewer', 'platform-admin')")
    public Map<String, Object> healthSecured(@AuthenticationPrincipal Jwt jwt) {
        return Map.of(
                "status", "ok",
                "service", "integration-service",
                "userId", jwt.getSubject());
    }
}
