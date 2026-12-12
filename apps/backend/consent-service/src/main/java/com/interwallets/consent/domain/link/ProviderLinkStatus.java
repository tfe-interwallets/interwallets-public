package com.interwallets.consent.domain.link;

/**
 * Lifecycle of a link between an InterWallets user and an external provider.
 *
 * <ul>
 *   <li>{@code LINKED}: the link has a consent that is still valid.</li>
 *   <li>{@code EXPIRED}: the consent ran out (T-18). It can be renewed without linking again (RF-48).</li>
 *   <li>{@code REVOKED}: terminal. Linking again creates a new row; this one stays as history.</li>
 * </ul>
 */
public enum ProviderLinkStatus {
    LINKED,
    REVOKED,
    EXPIRED
}
