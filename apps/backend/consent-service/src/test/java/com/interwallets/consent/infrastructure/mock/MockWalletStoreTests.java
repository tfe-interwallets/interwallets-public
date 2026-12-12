package com.interwallets.consent.infrastructure.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.interwallets.consent.api.mock.WalletResponses.WalletConnection;
import com.interwallets.consent.api.mock.WalletResponses.WalletSnapshot;
import java.util.List;
import org.junit.jupiter.api.Test;

/** ⚠️ MOCK — INTEGRACIÓN 1: rules of the in-memory, non-persistent wallet store. */
class MockWalletStoreTests {

    private final MockWalletStore store = new MockWalletStore();

    @Test
    void seedsEveryProviderLinkedWithAllAccounts() {
        WalletSnapshot snapshot = store.snapshot("ana");

        assertEquals(3, snapshot.connections().size());
        assertTrue(snapshot.connections().stream().allMatch(connection -> "linked".equals(connection.status())));
        assertEquals(List.of("junco-main", "junco-savings"), connection(snapshot, "junco").accounts());
        assertEquals(2_440_000L, snapshot.balances().get("junco-main"));
        assertEquals(List.of(), snapshot.unavailable());
        assertTrue(snapshot.syncedAt().matches("\\d{2}:\\d{2}"));
    }

    @Test
    void revokeThenReactivateKeepsAccounts() {
        WalletSnapshot revoked = store.change("ana", "junco", "revoke").orElseThrow();
        assertEquals("revoked", connection(revoked, "junco").status());

        WalletSnapshot reactivated = store.change("ana", "junco", "reactivate").orElseThrow();
        assertEquals("linked", connection(reactivated, "junco").status());
        assertEquals(List.of("junco-main", "junco-savings"), connection(reactivated, "junco").accounts());
    }

    @Test
    void rejectsTransitionsThatAreNotAllowed() {
        assertTrue(store.change("ana", "sauce", "link").isEmpty());
        assertTrue(store.change("ana", "sauce", "reactivate").isEmpty());
        assertTrue(store.change("ana", "unknown", "revoke").isEmpty());
        assertTrue(store.change("ana", "sauce", "delete").isEmpty());
    }

    @Test
    void usersDoNotShareState() {
        store.change("ana", "ceibo", "revoke");

        assertEquals("linked", connection(store.snapshot("bruno"), "ceibo").status());
    }

    private static WalletConnection connection(WalletSnapshot snapshot, String id) {
        return snapshot.connections().stream().filter(item -> item.id().equals(id)).findFirst().orElseThrow();
    }
}
