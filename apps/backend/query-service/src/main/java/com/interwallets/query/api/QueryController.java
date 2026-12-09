package com.interwallets.query.api;

import com.interwallets.common.model.Account;
import com.interwallets.query.infrastructure.client.ConsentServiceClient;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class QueryController {

    private final ConsentServiceClient consentServiceClient;

    public QueryController(ConsentServiceClient consentServiceClient) {
        this.consentServiceClient = consentServiceClient;
    }

    @GetMapping("/health-secured")
    @PreAuthorize("hasAnyRole('wallet-user', 'wallet-viewer', 'platform-admin')")
    public Map<String, Object> healthSecured(@AuthenticationPrincipal Jwt jwt) {
        return Map.of(
                "status", "ok",
                "service", "query-service",
                "userId", jwt.getSubject());
    }

    /**
     * Skeleton read model. The user id always comes from the token, never from the request.
     */
    @GetMapping("/api/queries/accounts")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public List<Account> accounts(@AuthenticationPrincipal Jwt jwt) {
        return consentServiceClient.linkedAccounts(UUID.fromString(jwt.getSubject()));
    }
}
