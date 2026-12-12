package com.interwallets.consent.api.provider;

import com.interwallets.consent.api.provider.dto.LinkRequest;
import com.interwallets.consent.domain.consent.ConsentScope;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Authorization rules of the consent API that depend on the request, used from {@code @PreAuthorize} as
 * {@code @consentAuthz}.
 */
@Component("consentAuthz")
public class ConsentAuthorization {

    private static final String TRANSFERS_WRITE = "SCOPE_transfers:write";

    /**
     * A TRANSFER consent needs scope {@code transfers:write} (RF-49). Any other request passes here: READ, no body,
     * or an unknown scope, which the controller answers as 400 instead of 403.
     */
    public boolean canGrant(Authentication authentication, LinkRequest body) {
        boolean wantsTransfer = body != null
                && ConsentScope.parse(body.scope()).filter(scope -> scope == ConsentScope.TRANSFER).isPresent();
        return !wantsTransfer
                || authentication.getAuthorities().stream()
                        .anyMatch(granted -> TRANSFERS_WRITE.equals(granted.getAuthority()));
    }
}
