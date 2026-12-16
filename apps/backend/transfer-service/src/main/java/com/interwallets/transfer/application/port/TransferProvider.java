package com.interwallets.transfer.application.port;

import com.interwallets.transfer.application.port.TransferAccounts.Account;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.ProviderResult;
import java.math.BigDecimal;
import java.util.UUID;

/** Local integration boundary. The provider checks funds atomically and deduplicates by reference. */
public interface TransferProvider {

    ProviderResult execute(Operation operation);

    /** Read-only lookup of the original write. Missing evidence is UNKNOWN, never a rejection. */
    ProviderResult lookup(UUID reference, UUID correlationId);

    record Operation(UUID reference, LegType type, Account account, BigDecimal amount, UUID correlationId) {
    }

    /** Transport failure with no conclusive evidence about the write. */
    class ReplyUnavailableException extends RuntimeException {
        public ReplyUnavailableException(String message) {
            super(message);
        }
    }
}
