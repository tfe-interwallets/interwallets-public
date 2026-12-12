package com.interwallets.consent.infrastructure.catalog;

import com.interwallets.consent.application.exception.UnknownProviderException;
import com.interwallets.consent.application.model.ProviderInfo;
import com.interwallets.consent.application.port.out.ProviderDirectory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Local catalog of providers and their accounts. SYNTHETIC DATA copied from the seed of each simulator
 * ({@code apps/backend/simulators/sim-*}); codes are the ones of the {@code provider} table of integration-service.
 *
 * <p>Every user sees the same accounts: the mapping between a Keycloak user and the holder of each simulator
 * ({@code customer-1}, {@code customer-2}, {@code cliente-3}) is pending for Integración 3, when
 * {@link CatalogProviderAccountsAdapter} is replaced by a client of integration-service.</p>
 */
@Component
public class ProviderCatalog implements ProviderDirectory {

    /** Raw account of a simulator, before masking. */
    record CatalogAccount(String externalAccountId, String currency) {
    }

    record CatalogEntry(ProviderInfo info, List<CatalogAccount> accounts) {
    }

    private static final Map<String, CatalogEntry> ENTRIES = new LinkedHashMap<>();

    static {
        add("sim-a", "Simulador A", new CatalogAccount("A-0001", "ARS"), new CatalogAccount("A-0002", "USD"));
        add("sim-b", "Simulador B", new CatalogAccount("B10001", "USD"), new CatalogAccount("B10002", "EUR"));
        // [OE7-EXTENSION] sim-c stays out of the reference version (two providers, B-22). Uncomment it in the
        // extension step of OE7 and record the change.
        // add("sim-c", "Simulador C", new CatalogAccount("10001", "EUR"), new CatalogAccount("10002", "ARS"));
    }

    private static void add(String code, String name, CatalogAccount... accounts) {
        ENTRIES.put(code, new CatalogEntry(new ProviderInfo(code, name), List.of(accounts)));
    }

    @Override
    public List<ProviderInfo> all() {
        return ENTRIES.values().stream().map(CatalogEntry::info).toList();
    }

    @Override
    public ProviderInfo require(String code) {
        return entry(code).info();
    }

    List<CatalogAccount> accounts(String code) {
        return entry(code).accounts();
    }

    private static CatalogEntry entry(String code) {
        CatalogEntry entry = code == null ? null : ENTRIES.get(code);
        if (entry == null) {
            throw new UnknownProviderException(code);
        }
        return entry;
    }
}
