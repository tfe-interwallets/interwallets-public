package com.interwallets.common.security;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The {@code /health-secured} readiness probe shared by every service (A-15 P6 #19).
 *
 * <p>It proves that method security and JWT propagation are wired: an authenticated caller whose token carries
 * {@code wallet-user}, {@code wallet-viewer} or {@code platform-admin} gets the caller's {@code sub} back. The
 * service name comes from {@code spring.application.name}.</p>
 *
 * <p>It is registered by {@link HealthSecuredEndpointAutoConfiguration} and deliberately lives outside it: a nested
 * {@code @RestController} inside a configuration class is treated as a member configuration class, so Spring would
 * also register it by type and try to autowire the service name from the context instead of using the factory
 * method argument.</p>
 */
@RestController
class HealthSecuredController {

    private final String service;

    HealthSecuredController(String service) {
        this.service = service;
    }

    /** Returning a plain {@link Map} is valid on both the servlet and the reactive stack. */
    @GetMapping("/health-secured")
    @PreAuthorize("hasAnyRole('wallet-user', 'wallet-viewer', 'platform-admin')")
    public Map<String, Object> healthSecured(@AuthenticationPrincipal Jwt jwt) {
        return Map.of(
                "status", "ok",
                "service", service,
                "userId", jwt.getSubject());
    }
}
