package com.interwallets.transfer.application;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/** Internal command after resolving linked accounts and their common currency. */
public record RegisterTransfer(
        String userSub,
        UUID idempotencyKey,
        UUID sourceAccountId,
        UUID destinationAccountId,
        long cents,
        String currency,
        UUID correlationId) {

    public RegisterTransfer {
        if (userSub == null || userSub.isBlank() || userSub.length() > 255) {
            throw new IllegalArgumentException("Invalid subject");
        }
        Objects.requireNonNull(idempotencyKey);
        Objects.requireNonNull(sourceAccountId);
        Objects.requireNonNull(destinationAccountId);
        Objects.requireNonNull(correlationId);
        if (sourceAccountId.equals(destinationAccountId)) {
            throw new TransferValidationException(TransferValidationException.Reason.SAME_ACCOUNT);
        }
        // numeric(19,4) allows 15 integral digits and the API uses two decimal places.
        if (cents <= 0 || cents > 99_999_999_999_999_999L) {
            throw new IllegalArgumentException("Amount outside the supported range");
        }
        if (currency == null || !currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Invalid currency");
        }
    }

    BigDecimal amount() {
        return BigDecimal.valueOf(cents, 2);
    }

    /** A new HTTP attempt can have a different correlation ID without changing the order. */
    String requestHash() {
        String input = String.join("|", sourceAccountId.toString(), destinationAccountId.toString(),
                Long.toString(cents), currency);
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
