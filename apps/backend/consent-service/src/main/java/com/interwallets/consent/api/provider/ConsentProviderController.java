package com.interwallets.consent.api.provider;

import com.interwallets.consent.api.provider.dto.LinkRequest;
import com.interwallets.consent.api.provider.dto.ProviderView;
import com.interwallets.consent.api.provider.dto.ProvidersResponse;
import com.interwallets.consent.application.ProviderLinkService;
import com.interwallets.consent.application.model.LinkResult;
import com.interwallets.consent.domain.consent.ConsentScope;
import com.interwallets.consent.security.StrongAuthentication;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Provider links and consents of the authenticated user (persistent implementation).
 *
 * <p>The user is always the token's {@code sub}. Reads need scope {@code accounts:read}; changes need the realm
 * role {@code wallet-user}, and a TRANSFER consent also needs scope {@code transfers:write} (RF-49), checked by
 * {@link ConsentAuthorization}.</p>
 */
// API P5 (Integración 3, before the web migrated from the mock): revoke on DELETE /{providerId}/link, renew on
// POST /{providerId}/link/renew, and link answers 201 when it creates the link and 200 when it already existed.
// Former paths, removed: DELETE /{providerId} and POST /{providerId}/renew (no consumer used them).
@RestController
@RequestMapping("/api/consent/providers")
public class ConsentProviderController {

    private final ProviderLinkService service;

    private final StrongAuthentication assurance;
    private final boolean integrated;

    public ConsentProviderController(ProviderLinkService service, StrongAuthentication assurance,
            @Value("${app.transfer.integrated:false}") boolean integrated) {
        this.integrated = integrated;
        this.assurance = assurance;
        this.service = service;
    }

    /** Every provider with its status for the user (RF-07). */
    @GetMapping
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public ProvidersResponse list(@AuthenticationPrincipal Jwt jwt) {
        List<ProviderView> providers = service.list(jwt.getSubject()).stream().map(ProviderView::of).toList();
        return new ProvidersResponse(providers, List.of());
    }

    /**
     * Links the provider (RF-04). Body optional: {@code {"scope": "READ" | "TRANSFER"}}, default READ.
     * 201 when the link is created, 200 when it already existed (repeated call, renewal or scope upgrade).
     */
    @PostMapping("/{providerId}/link")
    @PreAuthorize("hasRole('wallet-user') and @consentAuthz.canGrant(authentication, #body)")
    public ResponseEntity<ProviderView> link(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String providerId,
            @RequestBody(required = false) LinkRequest body) {
        requireVerification(jwt);
        LinkResult result = service.link(jwt.getSubject(), providerId, scope(body));
        ProviderView view = ProviderView.of(result.state());
        if (!result.created()) {
            return ResponseEntity.ok(view);
        }
        URI location = URI.create("/api/consent/providers/" + providerId);
        return ResponseEntity.created(location).body(view);
    }

    /** Revokes the link and its consent (RF-06). Idempotent. */
    @DeleteMapping("/{providerId}/link")
    @PreAuthorize("hasRole('wallet-user')")
    public ProviderView revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable String providerId) {
        return ProviderView.of(service.revoke(jwt.getSubject(), providerId));
    }

    /** Renews the consent with the same scope, without unlinking (RF-48). */
    @PostMapping("/{providerId}/link/renew")
    @PreAuthorize("hasRole('wallet-user')")
    public ProviderView renew(@AuthenticationPrincipal Jwt jwt, @PathVariable String providerId) {
        requireVerification(jwt);
        return ProviderView.of(service.renew(jwt.getSubject(), providerId));
    }

    private void requireVerification(Jwt jwt) {
        if (integrated) {
            assurance.requireRecent(jwt, Instant.now());
        }
    }

    private static ConsentScope scope(LinkRequest body) {
        if (body == null || body.scope() == null) {
            return ConsentScope.READ;
        }
        return ConsentScope.require(body.scope());
    }
}
