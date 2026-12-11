package com.interwallets.transfer.infrastructure.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.interwallets.transfer.api.TransferResponses.OwnTransfer;
import com.interwallets.transfer.api.TransferResponses.TransferDraft;
import com.interwallets.transfer.api.TransferResponses.TransferResult;
import com.interwallets.transfer.api.TransferResponses.TransferSnapshot;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** ⚠️ MOCK — INTEGRACIÓN 1: rules of the in-memory, non-persistent transfer store. */
class MockTransferStoreTests {

    private final MockTransferStore store = new MockTransferStore();

    @Test
    void seedsBalancesAndHistoryPerUser() {
        TransferSnapshot snapshot = store.snapshot("ana");

        assertEquals(5_840_000L, snapshot.balances().get("sauce-main"));
        assertEquals(4, snapshot.balances().size());
        assertEquals(5, snapshot.history().size());
        assertEquals("pending", snapshot.history().getFirst().status());
        assertEquals("provider", snapshot.history().get(1).rejection());
    }

    @Test
    void completedTransferDebitsOriginAndCreditsDestination() {
        TransferResult result = store.send("ana", key(), new TransferDraft("sauce-main", "ceibo-main", 100_000L));

        assertEquals("completed", result.transfer().status());
        assertEquals("Envío a Ceibo (Hard Back)", result.transfer().title());
        assertTrue(result.transfer().id().endsWith("-0045"));
        assertEquals(5_740_000L, result.snapshot().balances().get("sauce-main"));
        assertEquals(3_360_000L, result.snapshot().balances().get("ceibo-main"));
        assertEquals(result.transfer(), result.snapshot().history().getFirst());
    }

    @Test
    void amountAboveBalanceIsRejectedWithoutMovingMoney() {
        TransferResult result = store.send("ana", key(), new TransferDraft("junco-savings", "sauce-main", 1_000_001L));

        assertEquals("rejected", result.transfer().status());
        assertEquals("balance", result.transfer().rejection());
        assertEquals(1_000_000L, result.snapshot().balances().get("junco-savings"));
        assertEquals(5_840_000L, result.snapshot().balances().get("sauce-main"));
    }

    @Test
    void repeatedIdempotencyKeyReturnsTheSameTransfer() {
        String key = key();
        TransferDraft draft = new TransferDraft("sauce-main", "junco-main", 50_000L);

        OwnTransfer first = store.send("ana", key, draft).transfer();
        TransferResult second = store.send("ana", key, draft);

        assertEquals(first, second.transfer());
        assertEquals(5_790_000L, second.snapshot().balances().get("sauce-main"));
        assertEquals(6, second.snapshot().history().size());
    }

    @Test
    void checkResolvesPendingTransferToCompleted() {
        OwnTransfer pending = store.snapshot("ana").history().getFirst();

        TransferResult result = store.check("ana", pending.id()).orElseThrow();

        assertEquals("completed", result.transfer().status());
        assertEquals(2_250_000L, result.snapshot().balances().get("junco-savings"));
        assertEquals("completed", result.snapshot().history().getFirst().status());
        assertTrue(store.check("ana", "IW-000000-9999").isEmpty());
    }

    @Test
    void usersDoNotShareState() {
        store.send("ana", key(), new TransferDraft("sauce-main", "ceibo-main", 100_000L));

        assertEquals(5_840_000L, store.snapshot("bruno").balances().get("sauce-main"));
        assertEquals(5, store.snapshot("bruno").history().size());
    }

    private static String key() {
        return UUID.randomUUID().toString();
    }
}
