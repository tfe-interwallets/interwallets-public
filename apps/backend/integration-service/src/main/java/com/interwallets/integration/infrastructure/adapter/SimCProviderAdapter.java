package com.interwallets.integration.infrastructure.adapter;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.interwallets.common.model.Account;
import com.interwallets.common.model.Balance;
import com.interwallets.common.model.BalanceType;
import com.interwallets.common.model.Movement;
import com.interwallets.common.model.MovementDirection;
import com.interwallets.common.model.ProviderError;
import com.interwallets.integration.domain.port.ProviderAdapter;
import com.interwallets.integration.domain.port.ProviderCapabilityDescriptor;
import com.interwallets.integration.domain.port.ProviderOperationResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.web.client.RestClient;

/**
 * Provider C: {@code /api/cuentas}, Spanish field names, amounts in minor units sent as strings and local dates
 * {@code dd/MM/yyyy} without time or zone.
 *
 * <p>OE7 (third provider, added after the reference version {@code oe7-referencia}) implements the three reads
 * with the shared {@link ProviderReads} checks and no change to the common model or the port. Limitations:</p>
 * <ul>
 *   <li>Local dates are read in {@link #ZONE} at the start of the day: movements and balances carry day precision,
 *       and the {@code [from, to]} filter is reapplied after normalization.</li>
 *   <li>The calls are not signed: HMAC is only declared in {@link #capabilities()}, as with sim-a and sim-b (D-09).
 *   </li>
 *   <li>{@link #accounts(String)} has no consumer yet: the linked accounts still come from the consent-service
 *       catalog.</li>
 *   <li>Debit and credit stay {@code NOT_IMPLEMENTED}.</li>
 * </ul>
 */
public class SimCProviderAdapter implements ProviderAdapter {

    public static final String PROVIDER_CODE = "sim-c";

    static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    static final int PAGE_SIZE = 50;
    static final int MAX_PAGES = 40;

    private static final int VISIBLE_DIGITS = 4;

    private final RestClient rest;
    private final ProviderReads reads = new ProviderReads(PROVIDER_CODE);

    /** @param rest client with the base URL and the timeouts of {@code app.providers.sim-c} */
    public SimCProviderAdapter(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public String providerCode() {
        return PROVIDER_CODE;
    }

    /** sim-c answers every account; the adapter keeps the ones whose {@code titular} is the given holder. */
    @Override
    public List<Account> accounts(String externalUserId) {
        CuentasBody body = reads.call(() -> rest.get()
                .uri("/api/cuentas")
                .retrieve()
                .body(CuentasBody.class));
        List<Account> accounts = new ArrayList<>();
        for (CuentaItem item : reads.required(body.cuentas(), "cuentas")) {
            String numero = reads.required(item.numero(), "numero");
            if (externalUserId != null && externalUserId.equals(item.titular())) {
                accounts.add(new Account(
                        numero, PROVIDER_CODE, reads.currency(item.moneda()).getCurrencyCode(), mask(numero)));
            }
        }
        return accounts;
    }

    @Override
    public List<Balance> balances(String externalAccountId) {
        SaldoBody body = reads.call(() -> rest.get()
                .uri("/api/cuentas/{numero}/saldo", externalAccountId)
                .retrieve()
                .body(SaldoBody.class));
        reads.sameAccount(externalAccountId, body.numero());
        Currency currency = reads.currency(body.moneda());
        return List.of(new Balance(
                externalAccountId,
                PROVIDER_CODE,
                minorText(body.saldoDisponible(), currency, "saldoDisponible"),
                currency.getCurrencyCode(),
                BalanceType.AVAILABLE,
                startOfDay(body.actualizado(), "actualizado")));
    }

    @Override
    public List<Movement> movements(String externalAccountId, Instant from, Instant to) {
        Optional<String> desde = Optional.ofNullable(from).map(SimCProviderAdapter::format);
        Optional<String> hasta = Optional.ofNullable(to).map(SimCProviderAdapter::format);
        List<Movement> movements = new ArrayList<>();
        for (int page = 0; page < MAX_PAGES; page++) {
            int offset = page * PAGE_SIZE;
            MovimientosBody body = reads.call(() -> rest.get()
                    .uri(builder -> builder.path("/api/cuentas/{numero}/movimientos")
                            .queryParamIfPresent("desde", desde)
                            .queryParamIfPresent("hasta", hasta)
                            .queryParam("desdeIndice", offset)
                            .queryParam("tamano", PAGE_SIZE)
                            .build(externalAccountId))
                    .retrieve()
                    .body(MovimientosBody.class));
            reads.sameAccount(externalAccountId, body.numero());
            List<MovimientoItem> items = reads.required(body.movimientos(), "movimientos");
            reads.pageSize(items.size(), PAGE_SIZE);
            for (MovimientoItem item : items) {
                Movement normalized = movement(externalAccountId, item);
                Instant at = normalized.occurredAt();
                if ((from == null || !at.isBefore(from)) && (to == null || !at.isAfter(to))) {
                    movements.add(normalized);
                }
            }
            // pagina.total ignores desde/hasta in sim-c: a short page is the only reliable end.
            if (items.size() < PAGE_SIZE) {
                return movements;
            }
        }
        throw reads.malformed("more than " + MAX_PAGES + " pages of movements");
    }

    private Movement movement(String accountId, MovimientoItem item) {
        Currency currency = reads.currency(item.moneda());
        return new Movement(
                reads.required(item.movimiento(), "movimiento"),
                accountId,
                minorText(item.importe(), currency, "importe"),
                currency.getCurrencyCode(),
                direction(item.tipo()),
                startOfDay(item.fecha(), "fecha"),
                item.detalle());
    }

    private MovementDirection direction(String tipo) {
        return switch (reads.required(tipo, "tipo")) {
            case "DEBITO" -> MovementDirection.DEBIT;
            case "CREDITO" -> MovementDirection.CREDIT;
            default -> throw reads.malformed("invalid tipo " + tipo);
        };
    }

    /** Minor units sent as text ({@code "152000"} EUR → 1520.00). */
    private BigDecimal minorText(String value, Currency currency, String field) {
        reads.required(value, field);
        try {
            return reads.minor(Long.valueOf(value), currency, field);
        } catch (NumberFormatException ex) {
            throw reads.malformed("invalid " + field);
        }
    }

    /** {@code dd/MM/yyyy} → start of that day in {@link #ZONE}. */
    private Instant startOfDay(String value, String field) {
        reads.required(value, field);
        try {
            return LocalDate.parse(value, DATE).atStartOfDay(ZONE).toInstant();
        } catch (DateTimeParseException ex) {
            throw reads.malformed("invalid " + field);
        }
    }

    private static String format(Instant instant) {
        return DATE.format(instant.atZone(ZONE).toLocalDate());
    }

    /** Keeps the last 4 characters (RNF-41), like the consent-service catalog: {@code 10001} → {@code ****0001}. */
    static String mask(String numero) {
        String tail = numero.length() <= VISIBLE_DIGITS ? numero : numero.substring(numero.length() - VISIBLE_DIGITS);
        return "****" + tail;
    }

    /** {@code GET /api/cuentas}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record CuentasBody(List<CuentaItem> cuentas, Integer total) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record CuentaItem(String numero, String titular, String moneda) {
    }

    /** {@code GET /api/cuentas/{numero}/saldo}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record SaldoBody(String numero, String saldoDisponible, String moneda, String actualizado) {
    }

    /** {@code GET /api/cuentas/{numero}/movimientos}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record MovimientosBody(String numero, List<MovimientoItem> movimientos) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record MovimientoItem(String movimiento, String importe, String moneda, String tipo, String fecha, String detalle) {
    }

    @Override
    public ProviderOperationResult debit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // OE7: out of the extension scope (reads only). sim-c exposes POST /api/cuentas/{numero}/debito.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-c debit is not implemented", false, Instant.now()));
    }

    @Override
    public ProviderOperationResult credit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // OE7: out of the extension scope (reads only). sim-c exposes POST /api/cuentas/{numero}/credito.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-c credit is not implemented", false, Instant.now()));
    }

    @Override
    public List<ProviderCapabilityDescriptor> capabilities() {
        return List.of(
                new ProviderCapabilityDescriptor("accounts", "read", true, com.interwallets.integration.domain.AuthMode.HMAC),
                new ProviderCapabilityDescriptor("balances", "read", true, com.interwallets.integration.domain.AuthMode.HMAC),
                new ProviderCapabilityDescriptor("movements", "read", true, com.interwallets.integration.domain.AuthMode.HMAC),
                new ProviderCapabilityDescriptor("transfers", "debit", false, com.interwallets.integration.domain.AuthMode.HMAC),
                new ProviderCapabilityDescriptor("transfers", "credit", false, com.interwallets.integration.domain.AuthMode.HMAC));
    }

    public Set<String> supportedOperations() {
        return Set.of("accounts:read", "balances:read", "movements:read");
    }
}
