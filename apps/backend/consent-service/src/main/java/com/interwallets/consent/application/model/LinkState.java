package com.interwallets.consent.application.model;

import com.interwallets.consent.domain.link.ProviderLinkStatus;

/** Status of a provider as the user sees it: the link statuses plus "never linked". */
public enum LinkState {
    NOT_LINKED,
    LINKED,
    EXPIRED,
    REVOKED;

    public static LinkState of(ProviderLinkStatus status) {
        return switch (status) {
            case LINKED -> LINKED;
            case EXPIRED -> EXPIRED;
            case REVOKED -> REVOKED;
        };
    }
}
