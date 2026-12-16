package com.interwallets.transfer.security;

import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class TransferAssurance {
    private final long maxAge;

    public TransferAssurance(@Value("${app.security.otp-max-age:300}") long maxAge) {
        if (maxAge <= 0) {
            throw new IllegalArgumentException("OTP lifetime must be positive");
        }
        this.maxAge = maxAge;
    }

    // iat changes on refresh. Only the signed time of the factor itself proves freshness.
    public void requireRecent(Jwt jwt, Instant now) {
        Object verified = jwt.getClaims().get("otp_verified_at");
        long current = now.getEpochSecond();
        if ("transfer-service".equals(jwt.getClaimAsString("azp")) || !"2".equals(jwt.getClaimAsString("acr"))
                || !(verified instanceof Long || verified instanceof Integer)
                || ((Number) verified).longValue() > current
                || ((Number) verified).longValue() <= current - maxAge) {
            throw new AccessDeniedException("recent_otp_required");
        }
    }
}
