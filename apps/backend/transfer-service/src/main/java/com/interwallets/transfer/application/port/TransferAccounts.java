package com.interwallets.transfer.application.port;

import java.util.Optional;
import java.util.UUID;

/** The adapter must filter by subject, current TRANSFER consent and execution permissions. */
public interface TransferAccounts {

    Optional<Account> authorizedAccount(String subject, UUID linkedAccountId);

    record Account(String provider, String externalId, String currency) {
    }
}
