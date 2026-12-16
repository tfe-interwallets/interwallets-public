package com.interwallets.consent.api.internal;

import com.interwallets.consent.application.ProviderLinkService;
import com.interwallets.consent.application.TransferAuthorization;
import com.interwallets.consent.domain.consent.ConsentScope;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Service-to-service API for query-service and transfer-service, which call it with the user's token
 * (TokenRelay). The api-gateway denies {@code /internal/**}: this is not reachable from outside.
 */
@RestController
@RequestMapping("/internal/consent")
public class InternalConsentController {

    private final ProviderLinkService service;

    private final TransferAuthorization authorization;

    public InternalConsentController(ProviderLinkService service, TransferAuthorization authorization) {
        this.authorization = authorization;
        this.service = service;
    }

    public record Verification(String subject, UUID linkedAccountId, UUID orderId) {
    }

    @PostMapping("/verify")
    @PreAuthorize("hasAuthority('SCOPE_consent:verify') and authentication.tokenAttributes['azp'] == 'transfer-service'")
    public TransferAuthorization.Decision verify(@RequestBody Verification request) {
        return authorization.verify(request.subject(), request.linkedAccountId(), request.orderId());
    }

    /**
     * Accounts with an active consent that covers {@code scope} (RF-05). Expired or revoked links are left out
     * (T-18). Unlike the public API, it includes {@code externalAccountId}, which the callers need, plus the id
     * of the linked account and the provider name that query-service shows to the web.
     */
    @GetMapping("/accounts")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public List<InternalAccountView> accounts(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "READ") String scope) {
        return service.activeAccounts(jwt.getSubject(), ConsentScope.require(scope)).stream()
                .map(InternalAccountView::of)
                .toList();
    }
}
