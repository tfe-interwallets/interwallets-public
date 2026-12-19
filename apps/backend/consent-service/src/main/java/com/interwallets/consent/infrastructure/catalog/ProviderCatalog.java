package com.interwallets.consent.infrastructure.catalog;

import com.interwallets.consent.application.exception.UnknownProviderException;
import com.interwallets.consent.application.model.ProviderInfo;
import com.interwallets.consent.application.port.out.ProviderDirectory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Local catalog of providers and their accounts. SYNTHETIC DATA copied from the seed of each simulator
 * ({@code apps/backend/simulators/sim-*}); codes are the ones of the {@code provider} table of integration-service.
 *
 * The integration profile assigns synthetic wallets to each test subject.
 */
@Component
public class ProviderCatalog implements ProviderDirectory {

    private final TransferSubjects subjects;

    ProviderCatalog() {
        this(new TransferSubjects(false, "", "", ""));
    }

    @Autowired
    ProviderCatalog(TransferSubjects subjects) {
        this.subjects = subjects;
    }

    /** Raw account of a simulator, before masking. */
    record CatalogAccount(String externalAccountId, String currency, String holder) {
    }

    record CatalogEntry(ProviderInfo info, List<CatalogAccount> accounts) {
    }

    private static final Map<String, CatalogEntry> ENTRIES = new LinkedHashMap<>();

    static {
        add("sim-a", "Simulador A", true,
                new CatalogAccount("A-0001", "ARS", "customer-1"),
                new CatalogAccount("A-0002", "USD", "customer-1"));
        add("sim-b", "Simulador B", true,
                new CatalogAccount("B10001", "USD", "customer-2"),
                new CatalogAccount("B10002", "EUR", "customer-2"));
        // OE7: third provider, added after the reference version (oe7-referencia, B-22). Copy of the sim-c seed.
        add("sim-c", "Simulador C", false,
                new CatalogAccount("10001", "EUR", "cliente-3"),
                new CatalogAccount("10002", "ARS", "cliente-3"));
    }

    private static void add(String code, String name, boolean supportsTransfers, CatalogAccount... accounts) {
        ENTRIES.put(code, new CatalogEntry(new ProviderInfo(code, name, supportsTransfers), List.of(accounts)));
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

    List<CatalogAccount> ownedAccounts(String code, String subject) {
        // Both cliente-3 accounts belong to the primary synthetic portfolio.
        if ("sim-c".equals(code)) {
            return subjects.resolve(subject) == TransferSubjects.Portfolio.PRIMARY ? accounts(code) : List.of();
        }
        boolean firstProvider = "sim-a".equals(code);
        if (!firstProvider && !"sim-b".equals(code)) {
            return List.of();
        }
        return switch (subjects.resolve(subject)) {
            case PRIMARY -> {
                var accounts = new java.util.ArrayList<>(accounts(code));
                accounts.add(new CatalogAccount(firstProvider ? "A-0003" : "B10003", "ARS",
                        firstProvider ? "customer-1" : "customer-2"));
                yield List.copyOf(accounts);
            }
            case SECONDARY ->
                    List.of(new CatalogAccount(firstProvider ? "A-1001" : "B11001", "ARS",
                        firstProvider ? "customer-11" : "customer-12"));
            case READER ->
                    List.of(new CatalogAccount(firstProvider ? "A-2001" : "B12001", "ARS",
                        firstProvider ? "customer-21" : "customer-22"));
            case UNKNOWN -> List.of();
        };
    }

    @Override
    public Optional<String> holder(String subject, String provider, String externalAccountId) {
        return ownedAccounts(provider, subject).stream()
                .filter(account -> account.externalAccountId().equals(externalAccountId))
                .map(CatalogAccount::holder)
                .findFirst();
    }

    private static CatalogEntry entry(String code) {
        CatalogEntry entry = code == null ? null : ENTRIES.get(code);
        if (entry == null) {
            throw new UnknownProviderException(code);
        }
        return entry;
    }
}
