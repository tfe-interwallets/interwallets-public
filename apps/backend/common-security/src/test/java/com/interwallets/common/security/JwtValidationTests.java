package com.interwallets.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtValidationTests {

    private static final String ISSUER = "http://localhost:8180/realms/interwallets";
    private static final String AUDIENCE = "interwallets-api";

    private final OAuth2TokenValidator<Jwt> validator = JwtValidation.validator(ISSUER, AUDIENCE);

    @Test
    void acceptsATokenWithIssuerAudienceAndValidDates() {
        assertThat(validator.validate(token(ISSUER, List.of("account", AUDIENCE), 300)).hasErrors()).isFalse();
    }

    @Test
    void rejectsAMissingAudience() {
        assertThat(validator.validate(token(ISSUER, List.of("account"), 300)).getErrors())
                .anySatisfy(error -> assertThat(error.getDescription()).contains(AUDIENCE));
    }

    @Test
    void rejectsAnotherIssuer() {
        assertThat(validator.validate(token("http://evil/realms/x", List.of(AUDIENCE), 300)).hasErrors()).isTrue();
    }

    @Test
    void rejectsAnExpiredToken() {
        assertThat(validator.validate(token(ISSUER, List.of(AUDIENCE), -3600)).hasErrors()).isTrue();
    }

    @Test
    void requiresAnAudienceProperty() {
        assertThatIllegalStateException().isThrownBy(() -> new CommonSecurityProperties(" ", null, null));
    }

    @Test
    void actuatorProbesAreAlwaysPublic() {
        CommonSecurityProperties properties = new CommonSecurityProperties(AUDIENCE, List.of("/fallback"), null);

        assertThat(properties.allPublicPaths())
                .containsExactly("/actuator/health", "/actuator/health/**", "/actuator/info", "/fallback");
        assertThat(properties.deniedPaths()).isEmpty();
    }

    private static Jwt token(String issuer, List<String> audience, long expiresInSeconds) {
        Instant now = Instant.now();
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .issuer(issuer)
                .audience(audience)
                .subject("user-1")
                .issuedAt(now.minusSeconds(Math.max(0, -expiresInSeconds) + 10))
                .expiresAt(now.plusSeconds(expiresInSeconds))
                .build();
    }
}
