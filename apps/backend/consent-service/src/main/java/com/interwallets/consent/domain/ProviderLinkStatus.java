package com.interwallets.consent.domain;

/** Lifecycle of a link between an InterWallets user and an external provider. */
public enum ProviderLinkStatus {
    ACTIVE,
    REVOKED,
    EXPIRED
}
