package com.interwallets.query.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.BalanceType;
import com.interwallets.common.model.Movement;
import com.interwallets.common.model.MovementDirection;
import com.interwallets.query.api.QueryResponses.AccountBalance;
import com.interwallets.query.api.QueryResponses.BalanceSnapshot;
import com.interwallets.query.api.QueryResponses.BalanceTotal;
import com.interwallets.query.api.QueryResponses.MovementHistory;
import com.interwallets.query.api.QueryResponses.ProviderBalances;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.web.server.ResponseStatusException;

class RemoteQueryReaderTests {

    private static final Instant NOW = Instant.parse("2026-12-12T12:00:00Z");
    private static final CallContext CONTEXT = new CallContext("token", "corr-1");

    private static final LinkedAccount A_ARS = new LinkedAccount("uuid-a1", "A-0001", "sim-a", "Simulador A", "ARS", "****0001");
    private static final LinkedAccount A_USD = new LinkedAccount("uuid-a2", "A-0002", "sim-a", "Simulador A", "USD", "****0002");
    private static final LinkedAccount B_USD = new LinkedAccount("uuid-b1", "B10001", "sim-b", "Simulador B", "USD", "****0001");

    private static final Map<String, Balance> BALANCES = Map.of(
            "A-0001", new Balance("A-0001", "sim-a", new BigDecimal("1250.7500"), "ARS", BalanceType.AVAILABLE,
                    NOW.minusSeconds(60)),
            "A-0002", new Balance("A-0002", "sim-a", new BigDecimal("480.0000"), "USD", BalanceType.AVAILABLE,
                    NOW.minus(Duration.ofDays(3))),
            "B10001", new Balance("B10001", "sim-b", new BigDecimal("9876.54"), "USD", BalanceType.LEDGER,
                    NOW.minusSeconds(60)));

    @Test
    void keepsCurrenciesAndBalanceTypesApartAndMarksOldDataStale() {
        BalanceSnapshot snapshot = reader(List.of(A_ARS, A_USD, B_USD), working()).balances(CONTEXT);

        assertThat(snapshot.consultedAt()).isEqualTo(NOW.toString());
        assertThat(snapshot.providers()).extracting(ProviderBalances::providerId, ProviderBalances::status)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("sim-a", "ok"),
                        org.assertj.core.groups.Tuple.tuple("sim-b", "ok"));
        AccountBalance ars = snapshot.providers().getFirst().accounts().getFirst();
        assertThat(ars).isEqualTo(new AccountBalance(
                "uuid-a1", "****0001", "ARS", "AVAILABLE", 125_075L, NOW.minusSeconds(60).toString(), false));
        assertThat(snapshot.providers().getFirst().accounts().get(1).stale()).isTrue();
        assertThat(snapshot.totals()).containsExactly(
                new BalanceTotal("ARS", "AVAILABLE", 125_075L, true),
                new BalanceTotal("USD", "AVAILABLE", 48_000L, true),
                new BalanceTotal("USD", "LEDGER", 987_654L, true));
    }

    @Test
    void aProviderDownLeavesItsAmountsUnknownNeverZero() {
        ProviderReads reads = new StubReads() {
            @Override
            public List<Balance> balances(CallContext context, String providerCode, String externalAccountId) {
                if (providerCode.equals("sim-b")) {
                    throw new ProviderReadException("integration-service returned 503 for sim-b");
                }
                return super.balances(context, providerCode, externalAccountId);
            }
        };

        BalanceSnapshot snapshot = reader(List.of(A_ARS, A_USD, B_USD), reads).balances(CONTEXT);

        ProviderBalances simB = snapshot.providers().get(1);
        assertThat(simB.status()).isEqualTo("unavailable");
        assertThat(simB.accounts().getFirst().cents()).isNull();
        assertThat(simB.accounts().getFirst().balanceType()).isNull();
        // The USD totals are partial: an unknown USD amount is not added as zero.
        assertThat(snapshot.totals()).contains(new BalanceTotal("USD", "AVAILABLE", 48_000L, false));
        assertThat(snapshot.totals()).contains(new BalanceTotal("ARS", "AVAILABLE", 125_075L, true));
    }

    @Test
    void aSlowProviderIsCutAtTheBudget() {
        ProviderReads reads = new StubReads() {
            @Override
            public List<Balance> balances(CallContext context, String providerCode, String externalAccountId) {
                if (providerCode.equals("sim-a")) {
                    sleep(Duration.ofSeconds(5));
                }
                return super.balances(context, providerCode, externalAccountId);
            }
        };
        long start = System.nanoTime();

        BalanceSnapshot snapshot = reader(List.of(A_ARS, B_USD), reads, Duration.ofMillis(300)).balances(CONTEXT);

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
        assertThat(snapshot.providers()).extracting(ProviderBalances::status).containsExactly("unavailable", "ok");
    }

    @Test
    void relaysTheContextToEveryRead() {
        AtomicReference<CallContext> seen = new AtomicReference<>();
        ProviderReads reads = new StubReads() {
            @Override
            public List<Balance> balances(CallContext context, String providerCode, String externalAccountId) {
                seen.set(context);
                return super.balances(context, providerCode, externalAccountId);
            }
        };

        reader(List.of(A_ARS), reads).balances(CONTEXT);

        assertThat(seen.get()).isEqualTo(CONTEXT);
    }

    @Test
    void mergesMovementsWithSignedCentsNewestFirst() {
        MovementHistory history = reader(List.of(A_ARS, B_USD), working()).movements(CONTEXT);

        assertThat(history.movements()).extracting(
                        com.interwallets.query.api.QueryResponses.Movement::id,
                        com.interwallets.query.api.QueryResponses.Movement::cents,
                        com.interwallets.query.api.QueryResponses.Movement::kind)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("sim-b:B-TXN-0002", -52_000L, "debit"),
                        org.assertj.core.groups.Tuple.tuple("sim-a:A-MOV-0001", 50_000L, "credit"));
        assertThat(history.movements().getFirst().accountId()).isEqualTo("uuid-b1");
        assertThat(history.movements().get(1).title()).isEqualTo("Crédito");
        assertThat(history.accounts()).hasSize(2);
        assertThat(history.unavailableProviders()).isEmpty();
    }

    @Test
    void listsTheProvidersWhoseMovementsDidNotArrive() {
        ProviderReads reads = new StubReads() {
            @Override
            public List<Movement> movements(CallContext context, String providerCode, String externalAccountId) {
                if (providerCode.equals("sim-a")) {
                    throw new ProviderReadException("integration-service unreachable for sim-a");
                }
                return super.movements(context, providerCode, externalAccountId);
            }
        };

        MovementHistory history = reader(List.of(A_ARS, B_USD), reads).movements(CONTEXT);

        assertThat(history.unavailableProviders()).containsExactly("sim-a");
        assertThat(history.movements()).hasSize(1);
    }

    @Test
    void consentDelayCountsAgainstTheGlobalBudget() {
        ConsentAccounts slowConsent = context -> {
            sleep(Duration.ofMillis(200));
            return List.of(A_ARS, B_USD);
        };
        ProviderReads reads = new StubReads() {
            @Override
            public List<Balance> balances(CallContext context, String providerCode, String externalAccountId) {
                if (providerCode.equals("sim-a")) {
                    sleep(Duration.ofSeconds(2));
                }
                return super.balances(context, providerCode, externalAccountId);
            }
        };
        RemoteQueryReader reader = new RemoteQueryReader(slowConsent, reads, properties(Duration.ofMillis(350)), clock());
        long start = System.nanoTime();

        BalanceSnapshot snapshot = reader.balances(CONTEXT);

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(1));
        assertThat(snapshot.providers()).extracting(ProviderBalances::status).containsExactly("unavailable", "ok");
    }

    @Test
    void exhaustedBudgetInConsentSkipsProviderReads() {
        ConsentAccounts slowConsent = context -> {
            sleep(Duration.ofMillis(120));
            return List.of(A_ARS, B_USD);
        };
        AtomicInteger calls = new AtomicInteger();
        ProviderReads reads = new StubReads() {
            @Override
            public List<Balance> balances(CallContext context, String providerCode, String externalAccountId) {
                calls.incrementAndGet();
                return super.balances(context, providerCode, externalAccountId);
            }
        };
        RemoteQueryReader reader = new RemoteQueryReader(slowConsent, reads, properties(Duration.ofMillis(60)), clock());

        BalanceSnapshot snapshot = reader.balances(CONTEXT);

        assertThat(calls.get()).isZero();
        assertThat(snapshot.providers()).extracting(ProviderBalances::status)
                .containsExactly("unavailable", "unavailable");
    }

    @Test
    void unexpectedAndAuthFailuresAreNotHiddenAsProviderUnavailable() {
        ProviderReads deserializationBug = new StubReads() {
            @Override
            public List<Balance> balances(CallContext context, String providerCode, String externalAccountId) {
                if (providerCode.equals("sim-a")) {
                    throw new HttpMessageConversionException("bad json");
                }
                return super.balances(context, providerCode, externalAccountId);
            }
        };
        ProviderReads authRejected = new StubReads() {
            @Override
            public List<Movement> movements(CallContext context, String providerCode, String externalAccountId) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "expired");
            }
        };

        assertThatThrownBy(() -> reader(List.of(A_ARS, B_USD), deserializationBug).balances(CONTEXT))
                .isInstanceOf(HttpMessageConversionException.class);
        assertThatThrownBy(() -> reader(List.of(A_ARS), authRejected).movements(CONTEXT))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
                .isEqualTo(401);
    }

    @Test
    void failsTheWholeQueryWhenConsentDoesNotAnswer() {
        ConsentAccounts down = context -> {
            throw new DownstreamUnavailableException("down", null);
        };
        RemoteQueryReader reader = new RemoteQueryReader(down, working(), properties(Duration.ofSeconds(1)), clock());

        assertThatThrownBy(() -> reader.balances(CONTEXT)).isInstanceOf(DownstreamUnavailableException.class);
    }

    @Test
    void convertsAmountsToTheMinorUnit() {
        assertThat(RemoteQueryReader.cents(new BigDecimal("1250.7500"), "ARS")).isEqualTo(125_075L);
        assertThat(RemoteQueryReader.cents(new BigDecimal("9876.54"), "USD")).isEqualTo(987_654L);
        assertThat(RemoteQueryReader.cents(new BigDecimal("500"), "JPY")).isEqualTo(500L);
    }

    private static StubReads working() {
        return new StubReads();
    }

    private static RemoteQueryReader reader(List<LinkedAccount> accounts, ProviderReads reads) {
        return reader(accounts, reads, Duration.ofSeconds(2));
    }

    private static RemoteQueryReader reader(List<LinkedAccount> accounts, ProviderReads reads, Duration budget) {
        return new RemoteQueryReader(context -> accounts, reads, properties(budget), clock());
    }

    private static QueryProperties properties(Duration budget) {
        return new QueryProperties(false, Duration.ofHours(24), budget, URI.create("http://consent"),
                URI.create("http://integration"));
    }

    private static Clock clock() {
        return Clock.fixed(NOW, ZoneOffset.UTC);
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private static class StubReads implements ProviderReads {

        @Override
        public List<Balance> balances(CallContext context, String providerCode, String externalAccountId) {
            return List.of(BALANCES.get(externalAccountId));
        }

        @Override
        public List<Movement> movements(CallContext context, String providerCode, String externalAccountId) {
            return switch (externalAccountId) {
                case "A-0001" -> List.of(new Movement("A-MOV-0001", "A-0001", new BigDecimal("500.0000"), "ARS",
                        MovementDirection.CREDIT, NOW.minus(Duration.ofDays(2)), null));
                case "B10001" -> List.of(new Movement("B-TXN-0002", "B10001", new BigDecimal("520.00"), "USD",
                        MovementDirection.DEBIT, NOW.minus(Duration.ofDays(1)), "groceries"));
                default -> List.of();
            };
        }
    }
}
