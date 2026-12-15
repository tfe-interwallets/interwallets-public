package com.interwallets.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

/**
 * Registers the shared {@code /health-secured} readiness probe (A-15 P6 #19).
 *
 * <p>Registered as a bean (not component-scanned) because services scan their own package only. A service can opt out
 * with {@code app.health-secured.enabled=false}: the reactive api-gateway does, because this probe returns a plain
 * object and a reactive {@code @PreAuthorize} method must return a {@code Publisher}.</p>
 */
@AutoConfiguration
@ConditionalOnWebApplication
@ConditionalOnProperty(name = "app.health-secured.enabled", matchIfMissing = true)
public class HealthSecuredEndpointAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    HealthSecuredController healthSecuredController(
            @Value("${spring.application.name:unknown}") String applicationName) {
        return new HealthSecuredController(applicationName);
    }
}
