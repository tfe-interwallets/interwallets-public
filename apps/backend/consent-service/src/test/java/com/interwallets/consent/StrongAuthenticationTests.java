package com.interwallets.consent;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.interwallets.consent.security.StrongAuthentication;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;

class StrongAuthenticationTests {
    private static final Instant NOW = Instant.parse("2026-12-14T12:00:00Z");
    private final StrongAuthentication assurance = new StrongAuthentication(300);

    @Test
    void rejectsStaleFactorAfterRefresh() {
        assertDoesNotThrow(() -> assurance.requireRecent(token("2", 299), NOW));
        for (int age : new int[] {-1, 300, 301}) {
            assertThrows(AccessDeniedException.class, () -> assurance.requireRecent(token("2", age), NOW));
        }
    }

    @Test
    void deniesMissingEvidenceAndInsufficientAssurance() {
        assertThrows(AccessDeniedException.class, () -> assurance.requireRecent(token("1", 0), NOW));
        assertThrows(AccessDeniedException.class, () -> assurance.requireRecent(token("2", null), NOW));
    }

    private Jwt token(String level, Integer age) {
        var builder = Jwt.withTokenValue("synthetic").header("alg", "RS256")
                .issuedAt(NOW).subject("user").claim("acr", level);
        if (age != null) {
            builder.claim("otp_verified_at", NOW.minusSeconds(age).getEpochSecond());
        }
        return builder.build();
    }
}
