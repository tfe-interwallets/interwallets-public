package com.interwallets.transfer.domain;

import java.time.Instant;
import java.util.UUID;

public record TransferIntent(UUID id, String subject, UUID key, String hash,
        String sourceProvider, String sourceRef, String destinationProvider, String destinationRef,
        String currency, long cents, Instant expiresAt, UUID resumeOrder, UUID consumedBy) {
}
