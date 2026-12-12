package com.interwallets.common.security;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;

/** The token rules every service applies. */
public final class JwtValidation {

    private JwtValidation() {
    }

    /**
     * Expiry, not-before, issuer and audience (RNF-37). Public so the tests validate their tokens with exactly the
     * same rules; only the signing key differs.
     */
    public static OAuth2TokenValidator<Jwt> validator(String issuerUri, String audience) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuerUri),
                new AudienceValidator(audience));
    }
}
