package com.interwallets.consent.domain.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.interwallets.consent.domain.consent.Consent;
import com.interwallets.consent.domain.consent.ConsentScope;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Lifecycle rules of links and consents, without Spring or a database. */
class ProviderLinkLifecycleTests {

    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

    @Test
    void aNewLinkIsLinked() {
        ProviderLink link = ProviderLink.create("ana", "sim-a", T0);

        assertEquals(ProviderLinkStatus.LINKED, link.getStatus());
        assertEquals(T0, link.getLinkedAt());
        assertNull(link.getRevokedAt());
    }

    @Test
    void expiredLinksCanBeReactivatedButRevokedOnesCannot() {
        ProviderLink link = ProviderLink.create("ana", "sim-a", T0);

        link.expire(T0.plusSeconds(1));
        assertEquals(ProviderLinkStatus.EXPIRED, link.getStatus());
        assertThrows(InvalidLinkTransitionException.class, () -> link.expire(T0.plusSeconds(2)));

        link.reactivate(T0.plusSeconds(3));
        assertEquals(ProviderLinkStatus.LINKED, link.getStatus());

        link.revoke(T0.plusSeconds(4));
        assertEquals(ProviderLinkStatus.REVOKED, link.getStatus());
        assertEquals(T0.plusSeconds(4), link.getRevokedAt());
        assertThrows(InvalidLinkTransitionException.class, () -> link.revoke(T0.plusSeconds(5)));
        assertThrows(InvalidLinkTransitionException.class, () -> link.reactivate(T0.plusSeconds(5)));
        assertThrows(InvalidLinkTransitionException.class, () -> link.expire(T0.plusSeconds(5)));
    }

    @Test
    void aConsentIsActiveUntilItExpiresOrIsRevoked() {
        Consent consent = Consent.grant(UUID.randomUUID(), ConsentScope.READ, T0, Duration.ofDays(90));

        assertEquals(T0.plus(Duration.ofDays(90)), consent.getExpiresAt());
        assertTrue(consent.isActiveAt(T0.plus(Duration.ofDays(89))));
        assertFalse(consent.isActiveAt(T0.plus(Duration.ofDays(90))), "expiry instant is already expired");

        consent.revoke(T0.plusSeconds(10));
        consent.revoke(T0.plusSeconds(20));
        assertEquals(T0.plusSeconds(10), consent.getRevokedAt(), "revoking twice keeps the first time");
        assertFalse(consent.isActiveAt(T0.plusSeconds(11)));
    }

    @Test
    void transferCoversReadButReadDoesNotCoverTransfer() {
        assertTrue(ConsentScope.TRANSFER.covers(ConsentScope.READ));
        assertTrue(ConsentScope.TRANSFER.covers(ConsentScope.TRANSFER));
        assertTrue(ConsentScope.READ.covers(ConsentScope.READ));
        assertFalse(ConsentScope.READ.covers(ConsentScope.TRANSFER));
    }

    @Test
    void aConsentAuthorizesOnlyWhileActiveAndCoveringTheScope() {
        Consent read = Consent.grant(UUID.randomUUID(), ConsentScope.READ, T0, Duration.ofDays(90));

        assertTrue(read.authorizes(ConsentScope.READ, T0.plus(Duration.ofDays(1))));
        assertFalse(read.authorizes(ConsentScope.TRANSFER, T0.plus(Duration.ofDays(1))));
        assertFalse(read.authorizes(ConsentScope.READ, T0.plus(Duration.ofDays(90))), "expired");

        read.revoke(T0.plusSeconds(5));
        assertFalse(read.authorizes(ConsentScope.READ, T0.plusSeconds(6)), "revoked");

        Consent transfer = Consent.grant(UUID.randomUUID(), ConsentScope.TRANSFER, T0, Duration.ofDays(90));
        assertTrue(transfer.authorizes(ConsentScope.READ, T0.plus(Duration.ofDays(1))));
        assertTrue(transfer.authorizes(ConsentScope.TRANSFER, T0.plus(Duration.ofDays(1))));
    }

    @Test
    void expireIfLapsedOnlyTransitionsLinkedLinksAndReportsIt() {
        ProviderLink link = ProviderLink.create("ana", "sim-a", T0);

        assertFalse(link.expireIfLapsed(true, T0.plusSeconds(1)), "active consent keeps it LINKED");
        assertEquals(ProviderLinkStatus.LINKED, link.getStatus());

        assertTrue(link.expireIfLapsed(false, T0.plusSeconds(2)), "lapsed consent expires it");
        assertEquals(ProviderLinkStatus.EXPIRED, link.getStatus());

        assertFalse(link.expireIfLapsed(false, T0.plusSeconds(3)), "already expired");
    }

    @Test
    void scopesParseCaseInsensitively() {
        assertEquals(ConsentScope.TRANSFER, ConsentScope.parse(" transfer ").orElseThrow());
        assertTrue(ConsentScope.parse("ADMIN").isEmpty());
        assertTrue(ConsentScope.parse(null).isEmpty());
    }
}
