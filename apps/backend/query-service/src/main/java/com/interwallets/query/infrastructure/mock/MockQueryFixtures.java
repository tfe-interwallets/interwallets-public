package com.interwallets.query.infrastructure.mock;

import com.interwallets.common.model.BalanceType;
import com.interwallets.query.api.QueryResponses.AccountBalance;
import com.interwallets.query.api.QueryResponses.AccountRef;
import com.interwallets.query.api.QueryResponses.BalanceSnapshot;
import com.interwallets.query.api.QueryResponses.Movement;
import com.interwallets.query.api.QueryResponses.MovementHistory;
import com.interwallets.query.api.QueryResponses.MovementKind;
import com.interwallets.query.api.QueryResponses.MovementStatus;
import com.interwallets.query.api.QueryResponses.ProviderAvailability;
import com.interwallets.query.api.QueryResponses.ProviderBalances;
import com.interwallets.query.application.BalanceTotals;
import com.interwallets.query.application.CallContext;
import com.interwallets.query.application.MovementOrder;
import com.interwallets.query.application.QueryReader;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * ⚠️ MOCK — INTEGRACIÓN 3 (contrato v2). Datos de ejemplo EN MEMORIA, NO PERSISTENTES.
 * Activo solo con {@code app.query.mock-enabled=true} ({@code QUERY_MOCK_ENABLED}); la implementación real compone
 * consent-service + integration-service. Se mantiene para demos y para trabajar el front sin simuladores.
 *
 * <p>Los valores copian las semillas de sim-a y sim-b (cuentas, monedas, tipo de saldo e importes), con ids de
 * cuenta sintéticos y fechas relativas a "ahora". Todos los usuarios ven los mismos datos. sim-c queda fuera hasta
 * la extensión de OE7 ([OE7-EXTENSION]).</p>
 *
 * <p>SOLO CAMINO FELIZ: todos los proveedores responden. [ESCENARIO-DESACTIVADO] Los escenarios del mock de
 * Integración 1 ({@code ?query=initial|refresh}, {@code ?scenario=partial|error|empty}, {@code ?retry=1}) no se
 * implementan; con la implementación real se reproducen con {@code /sim-admin} de cada simulador.</p>
 */
@Component
@ConditionalOnProperty(name = "app.query.mock-enabled", havingValue = "true")
public class MockQueryFixtures implements QueryReader {

    private static final Logger log = LoggerFactory.getLogger(MockQueryFixtures.class);

    private static final String SIM_A = "sim-a";
    private static final String SIM_B = "sim-b";
    private static final Map<String, String> PROVIDER_NAMES = new LinkedHashMap<>();

    static {
        PROVIDER_NAMES.put(SIM_A, "Simulador A");
        PROVIDER_NAMES.put(SIM_B, "Simulador B");
    }

    private static final List<AccountRef> ACCOUNTS = List.of(
            new AccountRef("00000000-0000-4000-8000-00000000a001", SIM_A, "Simulador A", "****0001", "ARS"),
            new AccountRef("00000000-0000-4000-8000-00000000a002", SIM_A, "Simulador A", "****0002", "USD"),
            new AccountRef("00000000-0000-4000-8000-00000000b001", SIM_B, "Simulador B", "****0001", "USD"),
            new AccountRef("00000000-0000-4000-8000-00000000b002", SIM_B, "Simulador B", "****0002", "EUR"));

    /** accountId → (balance type, cents). sim-a informa saldo disponible y sim-b saldo contable. */
    private static final Map<String, MockBalance> BALANCES = Map.of(
            ACCOUNTS.get(0).accountId(), new MockBalance(BalanceType.AVAILABLE, 125_075L),
            ACCOUNTS.get(1).accountId(), new MockBalance(BalanceType.AVAILABLE, 48_000L),
            ACCOUNTS.get(2).accountId(), new MockBalance(BalanceType.LEDGER, 987_654L),
            ACCOUNTS.get(3).accountId(), new MockBalance(BalanceType.LEDGER, 125_000L));

    private static final List<Seed> MOVEMENTS = List.of(
            new Seed("sim-a:A-MOV-0001", 0, "Depósito", MovementKind.CREDIT, 50_000L),
            new Seed("sim-a:A-MOV-0002", 0, "Compra", MovementKind.DEBIT, -12_050L),
            new Seed("sim-a:A-MOV-0003", 0, "Transferencia recibida", MovementKind.CREDIT, 30_000L),
            new Seed("sim-a:A-MOV-0004", 1, "Suscripción", MovementKind.DEBIT, -8_000L),
            new Seed("sim-a:A-MOV-0005", 1, "Reembolso", MovementKind.CREDIT, 20_000L),
            new Seed("sim-b:B-TXN-0001", 2, "payroll", MovementKind.CREDIT, 250_000L),
            new Seed("sim-b:B-TXN-0002", 2, "groceries", MovementKind.DEBIT, -52_000L),
            new Seed("sim-b:B-TXN-0003", 3, "refund", MovementKind.CREDIT, 100_000L));

    private final Clock clock = Clock.systemUTC();

    @EventListener(ApplicationReadyEvent.class)
    void warnMockActive() {
        log.warn("MOCK activo: query-service responde datos en memoria no persistentes (app.query.mock-enabled=true)");
    }

    @Override
    public List<AccountRef> accounts(CallContext context) {
        return ACCOUNTS;
    }

    @Override
    public BalanceSnapshot balances(CallContext context) {
        Instant now = now();
        Instant updatedAt = now.minus(Duration.ofMinutes(5));
        List<ProviderBalances> providers = PROVIDER_NAMES.entrySet().stream()
                .map(provider -> new ProviderBalances(
                        provider.getKey(),
                        provider.getValue(),
                        ProviderAvailability.OK,
                        ACCOUNTS.stream()
                                .filter(account -> account.providerId().equals(provider.getKey()))
                                .map(account -> {
                                    MockBalance balance = BALANCES.get(account.accountId());
                                    return new AccountBalance(account.accountId(), account.maskedRef(),
                                            account.currency(), balance.type(), balance.cents(), updatedAt, false);
                                })
                                .toList()))
                .toList();
        return new BalanceSnapshot(now, providers, BalanceTotals.of(providers));
    }

    @Override
    public MovementHistory movements(CallContext context, Instant from, Instant to) {
        Instant now = now();
        List<Movement> movements = MOVEMENTS.stream()
                .map(seed -> {
                    AccountRef account = accountOf(seed);
                    Instant occurredAt = now.minus(
                            Duration.ofHours(3L + seed.daysAgo() * 24L + MOVEMENTS.indexOf(seed)));
                    return new Movement(seed.id(), account.accountId(), seed.title(), seed.kind(),
                            MovementStatus.COMPLETED, occurredAt, seed.cents(), account.currency());
                })
                .filter(movement -> withinRange(movement.occurredAt(), from, to))
                .sorted(MovementOrder.NEWEST_FIRST)
                .toList();
        return new MovementHistory(now, ACCOUNTS, movements, List.of());
    }

    private static boolean withinRange(Instant instant, Instant from, Instant to) {
        return (from == null || !instant.isBefore(from)) && (to == null || !instant.isAfter(to));
    }

    /** A-MOV-0001..0003 → A-0001 (ARS); A-MOV-0004..0005 → A-0002 (USD); B-TXN-0001..0002 → B10001; 0003 → B10002. */
    private static AccountRef accountOf(Seed seed) {
        int index = switch (seed.id()) {
            case "sim-a:A-MOV-0001", "sim-a:A-MOV-0002", "sim-a:A-MOV-0003" -> 0;
            case "sim-a:A-MOV-0004", "sim-a:A-MOV-0005" -> 1;
            case "sim-b:B-TXN-0001", "sim-b:B-TXN-0002" -> 2;
            default -> 3;
        };
        return ACCOUNTS.get(index);
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }

    private record MockBalance(BalanceType type, long cents) {
    }

    private record Seed(String id, int daysAgo, String title, MovementKind kind, long cents) {
    }
}
