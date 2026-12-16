package com.interwallets.transfer.infrastructure.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

public class ServiceIdentity {
    private final RestClient issuer;
    private final String secret;

    public ServiceIdentity(RestClient issuer, String secret) {
        this.issuer = issuer;
        this.secret = secret;
    }

    private record Token(@JsonProperty("access_token") String value) {
    }

    public String token() {
        var body = new LinkedMultiValueMap<String, String>();
        body.add("grant_type", "client_credentials");
        body.add("client_id", "transfer-service");
        body.add("client_secret", secret);
        var token = issuer.post().uri("/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(body).retrieve().body(Token.class);
        if (token == null || token.value() == null || token.value().isBlank()) {
            throw new AccessDeniedException("service_identity_unavailable");
        }
        return token.value();
    }

    public static Jwt user() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)
                || "transfer-service".equals(jwt.getClaimAsString("azp"))) {
            throw new AccessDeniedException("user_required");
        }
        return jwt;
    }
}
