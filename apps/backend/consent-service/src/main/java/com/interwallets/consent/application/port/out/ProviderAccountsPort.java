package com.interwallets.consent.application.port.out;

import com.interwallets.common.model.Account;
import java.util.List;

/**
 * Accounts that a user holds at a provider, read when the provider is linked (RF-04).
 *
 * <p>Today it is answered by a local catalog. When integration-service exposes its endpoints (Integración 3),
 * the adapter becomes an HTTP client and this port does not change.</p>
 */
public interface ProviderAccountsPort {

    /** Accounts with a masked reference ({@code maskedRef}); never the full account number (RNF-41). */
    List<Account> accountsFor(String providerCode, String userSub);
}
