package com.interwallets.consent.infrastructure.catalog;

import com.interwallets.common.model.Account;
import com.interwallets.consent.application.port.out.ProviderAccountsPort;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Answers the accounts of a provider from the local {@link ProviderCatalog}.
 *
 * <p>Replace with a client of integration-service (Integración 3): the {@link ProviderAccountsPort} stays.</p>
 */
@Component
public class CatalogProviderAccountsAdapter implements ProviderAccountsPort {

    private static final int VISIBLE_DIGITS = 4;

    private final ProviderCatalog catalog;

    public CatalogProviderAccountsAdapter(ProviderCatalog catalog) {
        this.catalog = catalog;
    }

    @Override
    public List<Account> accountsFor(String providerCode, String userSub) {
        return catalog.accounts(providerCode).stream()
                .map(account -> new Account(
                        account.externalAccountId(), providerCode, account.currency(), mask(account.externalAccountId())))
                .toList();
    }

    /** Keeps the last 4 characters (RNF-41): {@code A-0001} → {@code ****0001}. */
    static String mask(String externalAccountId) {
        String tail = externalAccountId.length() <= VISIBLE_DIGITS
                ? externalAccountId
                : externalAccountId.substring(externalAccountId.length() - VISIBLE_DIGITS);
        return "****" + tail;
    }
}
