package com.interwallets.consent.infrastructure.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.interwallets.common.model.Account;
import com.interwallets.consent.application.exception.UnknownProviderException;
import com.interwallets.consent.application.model.ProviderInfo;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProviderCatalogTests {

    private final ProviderCatalog catalog = new ProviderCatalog();
    private final CatalogProviderAccountsAdapter adapter = new CatalogProviderAccountsAdapter(catalog);

    @Test
    void listsTheSimulatorsInOrder() {
        // [OE7-EXTENSION] sim-c is commented out of the catalog until the OE7 extension.
        assertEquals(List.of("sim-a", "sim-b"), catalog.all().stream().map(ProviderInfo::code).toList());
        assertThrows(UnknownProviderException.class, () -> catalog.require("sim-c"));
        assertThrows(UnknownProviderException.class, () -> catalog.require("sim-x"));
        assertThrows(UnknownProviderException.class, () -> catalog.require(null));
    }

    @Test
    void answersTheSeedAccountsWithAMaskedReference() {
        List<Account> accounts = adapter.accountsFor("sim-b", "ana");

        assertEquals(List.of(
                new Account("B10001", "sim-b", "USD", "****0001"),
                new Account("B10002", "sim-b", "EUR", "****0002")), accounts);
    }

    @Test
    void masksKeepingTheLastFourCharacters() {
        assertEquals("****0001", CatalogProviderAccountsAdapter.mask("A-0001"));
        assertEquals("****123", CatalogProviderAccountsAdapter.mask("123"));
    }
}
