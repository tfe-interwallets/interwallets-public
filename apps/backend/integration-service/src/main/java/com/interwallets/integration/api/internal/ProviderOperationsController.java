package com.interwallets.integration.api.internal;

import com.interwallets.integration.application.OperationGrantVerifier;
import com.interwallets.integration.domain.port.OperationOutcome;
import com.interwallets.integration.domain.port.ProviderAdapter;
import com.interwallets.integration.domain.port.ProviderOperation;
import com.interwallets.integration.infrastructure.adapter.ProviderAdapterRegistry;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@ConditionalOnProperty(name = "app.transfer.integrated", havingValue = "true")
@RequestMapping("/internal/integration/providers/{provider}/accounts/{account}/operations")
public class ProviderOperationsController {
    private final ProviderAdapterRegistry registry;
    private final OperationGrantVerifier grants;
    private final long otpMaxAge;

    public ProviderOperationsController(ProviderAdapterRegistry registry, OperationGrantVerifier grants,
            @Value("${app.security.otp-max-age:300}") long otpMaxAge) {
        if (otpMaxAge <= 0) {
            throw new IllegalArgumentException("OTP lifetime must be positive");
        }
        this.otpMaxAge = otpMaxAge;
        this.registry = registry;
        this.grants = grants;
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('SCOPE_transfers:write','SCOPE_operations:resume')")
    public OperationOutcome execute(@PathVariable String provider, @PathVariable String account,
            @RequestBody ProviderOperation op, @RequestHeader("X-Grant-Expires") long expires,
            @RequestHeader("X-Operation-Grant") String proof, @AuthenticationPrincipal Jwt jwt) {
        if (!account.equals(op.account()) || op.cents() <= 0 || op.orderId() == null || op.reference() == null
                || op.currency() == null || !op.currency().matches("[A-Z]{3}") || op.kind() == null
                || !op.kind().matches("DEBIT|CREDIT|REFUND") || !validHolder(op.holder())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        grants.verify(provider, op, expires, proof);
        if ("transfer-service".equals(jwt.getClaimAsString("azp"))) {
            if ("DEBIT".equals(op.kind())) {
                throw new AccessDeniedException("technical_debit_denied");
            }
        } else if (!hasRecentOtp(jwt)) {
            return new OperationOutcome("NOT_DISPATCHED", null, "recent_otp_required");
        }
        return adapter(provider).execute(op);
    }

    @GetMapping("/{reference}")
    @PreAuthorize("hasAuthority('SCOPE_operations:lookup') and authentication.tokenAttributes['azp'] == 'transfer-service'")
    public OperationOutcome lookup(@PathVariable String provider, @PathVariable String account,
            @PathVariable UUID reference, @RequestParam UUID orderId, @RequestParam String holder) {
        if (!validHolder(holder)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return adapter(provider).lookup(new ProviderOperation(account, holder, reference, "LOOKUP", 0, "", null, orderId));
    }

    private boolean hasRecentOtp(Jwt jwt) {
        Object verified = jwt.getClaims().get("otp_verified_at");
        if (!"2".equals(jwt.getClaimAsString("acr")) || !(verified instanceof Long || verified instanceof Integer)) {
            return false;
        }
        long now = Instant.now().getEpochSecond();
        long timestamp = ((Number) verified).longValue();
        return timestamp <= now && timestamp > now - otpMaxAge;
    }

    private boolean validHolder(String holder) {
        return holder != null && holder.matches("customer-[0-9]+");
    }

    private ProviderAdapter adapter(String provider) {
        return registry.find(provider).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
