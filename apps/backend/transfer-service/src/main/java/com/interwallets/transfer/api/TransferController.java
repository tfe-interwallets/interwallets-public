package com.interwallets.transfer.api;

import com.interwallets.transfer.api.TransferResponses.TransferDraft;
import com.interwallets.transfer.api.TransferResponses.TransferResult;
import com.interwallets.transfer.api.TransferResponses.TransferSnapshot;
import com.interwallets.transfer.application.TransferCheck;
import com.interwallets.transfer.application.TransferOperations;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Own transfers consumed by the web BFF. Only the JWT determines the user. */
@RestController
public class TransferController {

    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", Pattern.CASE_INSENSITIVE);

    private final Optional<TransferOperations> operations;
    private final Optional<TransferCheck> checks;

    public TransferController(Optional<TransferOperations> operations, Optional<TransferCheck> checks) {
        this.operations = operations;
        this.checks = checks;
    }

    // Disabling the demo must never silently select another in-memory store.
    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "transfers_unavailable");
    }

    /** Balances per account and history, newest first (front {@code TransferSnapshot}). */
    @GetMapping("/api/transfers")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public TransferSnapshot transfers(@AuthenticationPrincipal Jwt jwt) {
        return operations.orElseThrow(TransferController::unavailable).snapshot(jwt.getSubject());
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
                || !StringUtils.hasText(draft.account())
                || !StringUtils.hasText(draft.destination())
                || draft.account().equals(draft.destination())
                || draft.cents() == null
                || draft.cents() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_transfer");
        }

        try {
            return operations.orElseThrow(TransferController::unavailable)
                    .send(jwt.getSubject(), idempotencyKey, draft);
        } catch (TransferOperations.UnknownAccountException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_transfer", ex);
        }
    }

    /** Checks the status of a transfer. 404 when it does not exist. */
    @PostMapping("/api/transfers/{transferId}/check")
    @PreAuthorize("hasAuthority('SCOPE_transfers:write')")
    public TransferResult check(@AuthenticationPrincipal Jwt jwt, @PathVariable String transferId) {
        return checks.orElseThrow(TransferController::unavailable)
                .check(jwt.getSubject(), transferId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "transfer_not_found"));
    }
}
