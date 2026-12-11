package com.interwallets.transfer.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;

/**
 * Request and response contracts of the transfer endpoints, matching exactly the shapes the web front
 * consumes ({@code apps/web/lib/transfers/demo-transfers.ts}). Amounts are integer cents.
 */
public final class TransferResponses {

    private TransferResponses() {
    }

    /** Front type {@code TransferDraft}: origin account, destination account and positive amount. */
    public record TransferDraft(String account, String destination, Long cents) {
    }

    /**
     * Front type {@code OwnTransfer}. {@code cents} is positive; {@code rejection} is
     * {@code "balance"} or {@code "provider"} and only present when {@code status} is {@code rejected}.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OwnTransfer(
            String id,
            String title,
            String kind,
            String account,
            String destination,
            String occurredAt,
            String status,
            long cents,
            String rejection) {

        public OwnTransfer withStatus(String newStatus, String newRejection) {
            return new OwnTransfer(id, title, kind, account, destination, occurredAt, newStatus, cents, newRejection);
        }
    }

    /** Front type {@code TransferSnapshot}: balance per account and transfer history (newest first). */
    public record TransferSnapshot(Map<String, Long> balances, List<OwnTransfer> history) {
    }

    /** Front type {@code TransferResult}: the full snapshot after the command plus the affected transfer. */
    public record TransferResult(TransferSnapshot snapshot, OwnTransfer transfer) {
    }
}
