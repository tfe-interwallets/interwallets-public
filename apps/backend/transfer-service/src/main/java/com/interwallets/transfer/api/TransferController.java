package com.interwallets.transfer.api;

import com.interwallets.transfer.api.TransferResponses.TransferDraft;
import com.interwallets.transfer.api.TransferResponses.TransferResult;
import com.interwallets.transfer.api.TransferResponses.TransferSnapshot;
import com.interwallets.transfer.infrastructure.mock.MockTransferStore;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Own transfers between the user's accounts, consumed by the web BFF ({@code /api/bff/transfers}).
 *
 * <p>⚠️ MOCK — INTEGRACIÓN 1: every endpoint answers from {@link MockTransferStore}, an in-memory,
 * per-user, NON-PERSISTENT store. Happy path only. The user id always comes from the token.</p>
 *
 * <p>[ESCENARIO-DESACTIVADO] Not implemented here (they were simulated by the front MSW mock):
 * {@code ?scenario=empty|single}, the client-chosen {@code outcome} when sending ({@code ?result=}) and the
 * client-chosen resolution when checking ({@code ?verification=}). Unknown parameters/fields are ignored.</p>
 */
@RestController
public class TransferController {

    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("^[\\da-fA-F-]{36}$");

    private final MockTransferStore store;

    public TransferController(MockTransferStore store) {
        this.store = store;
    }

    /** Balances per account and history, newest first (front {@code TransferSnapshot}). */
    @GetMapping("/api/transfers")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public TransferSnapshot transfers(@AuthenticationPrincipal Jwt jwt) {
        return store.snapshot(jwt.getSubject());
    }

    /**
     * Sends a transfer. Requires an {@code Idempotency-Key} UUID header: repeating it returns the same transfer.
     * 400 when the key or the draft is invalid (same rules as the former front mock).
     */
    @PostMapping("/api/transfers")
    @PreAuthorize("hasAuthority('SCOPE_transfers:write')")
    public TransferResult send(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) TransferDraft draft) {
        if (idempotencyKey == null || !IDEMPOTENCY_KEY.matcher(idempotencyKey).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_idempotency_key");
        }
        if (draft == null
                || !MockTransferStore.isKnownAccount(draft.account())
                || !MockTransferStore.isKnownAccount(draft.destination())
                || draft.account().equals(draft.destination())
                || draft.cents() == null
                || draft.cents() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_transfer");
        }
        return store.send(jwt.getSubject(), idempotencyKey, draft);
    }

    /** Checks the status of a transfer. A pending transfer resolves to completed. 404 when it does not exist. */
    @PostMapping("/api/transfers/{transferId}/check")
    @PreAuthorize("hasAuthority('SCOPE_transfers:write')")
    public TransferResult check(@AuthenticationPrincipal Jwt jwt, @PathVariable String transferId) {
        return store.check(jwt.getSubject(), transferId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "transfer_not_found"));
    }
}
