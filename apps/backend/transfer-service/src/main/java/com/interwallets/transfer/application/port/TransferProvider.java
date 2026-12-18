package com.interwallets.transfer.application.port;

import com.interwallets.transfer.application.port.TransferAccounts.Account;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.ProviderResult;
import java.math.BigDecimal;
import java.util.UUID;

/** Local integration boundary. The provider checks funds atomically and deduplicates by reference. */
public interface TransferProvider {

    void validateTransfer(Account source, Account destination, BigDecimal amount);

    /** Resolve credentials and sign before persisting a possible dispatch. */
    PreparedWrite prepare(Operation operation);

    @FunctionalInterface
    interface PreparedWrite {
        ProviderResult dispatch();
    }

    class PreparationUnavailableException extends RuntimeException {
        public PreparationUnavailableException(Throwable cause) {
            super(cause);
        }
    }

    /** Integration has explicitly guaranteed that no debit reached the provider. */
    class ReconfirmationRequiredException extends RuntimeException {
    }

    /** Read-only lookup of the original write. Missing evidence is UNKNOWN, never a rejection. */
    ProviderResult lookup(Operation operation);

    record Operation(UUID reference, LegType type, Account account, BigDecimal amount, UUID correlationId,
            UUID orderId, UUID originalDebit) {
    }

    /** Transport failure with no conclusive evidence about the write. */
    class ReplyUnavailableException extends RuntimeException {
        public ReplyUnavailableException(String message) {
            super(message);
        }
    }
}
