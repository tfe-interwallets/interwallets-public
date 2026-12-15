package com.interwallets.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.security.oauth2.jwt.Jwt;

/** The shared {@code /health-secured} probe (A-15 P6 #19): registered by default, opt-out by property. */
class HealthSecuredEndpointTests {

    private final WebApplicationContextRunner context = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(HealthSecuredEndpointAutoConfiguration.class));

    @Test
    void answersTheServiceNameAndTheCaller() {
        context.withPropertyValues("spring.application.name=query-service").run(ctx -> {
            assertThat(ctx).hasSingleBean(HealthSecuredController.class);

            Jwt jwt = Jwt.withTokenValue("token")
                    .header("alg", "none")
                    .subject("user-1")
                    .issuedAt(Instant.now())
                    .build();

            assertThat(ctx.getBean(HealthSecuredController.class).healthSecured(jwt))
                    .containsEntry("status", "ok")
                    .containsEntry("service", "query-service")
                    .containsEntry("userId", "user-1");
        });
    }

    @Test
    void usesUnknownWithoutApplicationName() {
        context.run(ctx -> assertThat(ctx.getBean(HealthSecuredController.class)
                        .healthSecured(Jwt.withTokenValue("t").header("alg", "none").subject("u").build()))
                .containsEntry("service", "unknown"));
    }

    @Test
    void aServiceCanOptOut() {
        context.withPropertyValues("app.health-secured.enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(HealthSecuredController.class));
    }
}
