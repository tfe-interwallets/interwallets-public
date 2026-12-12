package com.interwallets.query.infrastructure.mock;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * [MOCK-INTEGRACION-1] INACTIVO desde Integración 3: no es un bean y nadie lo usa. Se conserva, sin borrarlo,
 * como referencia de la demo con el catálogo fijo Sauce/Junco/Ceibo (solo ARS, un único total). Los records de
 * ese contrato viven anidados al final. El mock activo es {@link MockQueryFixtures} (contrato v2).
 *
 * <p>⚠️ MOCK — INTEGRACIÓN 1. Datos de ejemplo EN MEMORIA, NO PERSISTENTES.
 * Este servicio no guarda estado: cada consulta arma la respuesta desde constantes fijas.
 * No usa base de datos ni proveedores reales (integration-service / simuladores). Reemplazar por la
 * implementación real que agregue los saldos y movimientos de los proveedores vinculados.
 * SOLO CAMINO FELIZ: no simula respuestas parciales, caídas de proveedor ni fallas forzadas.
 *
 * <p>Los valores replican los fixtures que el front usaba con MSW
 * ({@code exampleBalances}, {@code exampleMovements}, {@code walletBalances}) para que la UI se vea igual.
 * Las fechas son relativas al día actual: lo que en el front era 2026-12-01 ahora es "hoy".</p>
 *
 * <p>[ESCENARIO-DESACTIVADO] Escenarios del mock del front que este mock NO implementa:</p>
 * <ul>
 *   <li>Saldos {@code ?query=initial}: la primera consulta venía sin Ceibo ({@code null}) y
 *       {@code ?query=refresh} la completaba. Acá siempre vienen las tres billeteras.</li>
 *   <li>Movimientos {@code ?scenario=partial|error|empty} y {@code ?retry=1}: Junco sin respuesta,
 *       todas caídas o historial vacío. Acá {@code unavailableWallets} siempre es vacío.</li>
 * </ul>
 *
 * <p>Limitación aceptada: estos saldos NO reflejan las transferencias nuevas, que viven en el mock
 * en memoria de transfer-service.</p>
 */
@Deprecated
public final class Integration1QueryFixtures {

    private static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter ID_DAY = DateTimeFormatter.ofPattern("yyMMdd");

    /** Saldo por cuenta, en centavos (front: {@code walletBalances}). */
    private static final Map<String, Long> ACCOUNT_BALANCES = new LinkedHashMap<>();

    /** Billetera (nombre visible) y sus cuentas, en el orden del catálogo del front. */
    private static final Map<String, List<String>> WALLET_ACCOUNTS = new LinkedHashMap<>();

    static {
        ACCOUNT_BALANCES.put("sauce-main", 5_840_000L);
        ACCOUNT_BALANCES.put("junco-main", 2_440_000L);
        ACCOUNT_BALANCES.put("junco-savings", 1_000_000L);
        ACCOUNT_BALANCES.put("ceibo-main", 3_260_000L);
        WALLET_ACCOUNTS.put("Sauce", List.of("sauce-main"));
        WALLET_ACCOUNTS.put("Junco", List.of("junco-main", "junco-savings"));
        WALLET_ACCOUNTS.put("Ceibo", List.of("ceibo-main"));
    }

    /** Movimientos del historial principal (front: {@code exampleMovements}). */
    private static final List<Seed> MOVEMENTS = List.of(
            new Seed(0, "18:42", 44, "Transferencia recibida (Hard Back)", "received", "sauce-main", null, "completed", 2_850_000),
            new Seed(0, "16:20", 43, "Pago de internet (Hard Back)", "service", "junco-main", null, "completed", -1_485_000),
            new Seed(0, "12:08", 42, "Envío a Junco (Hard Back)", "transfer", "sauce-main", "junco-main", "pending", -1_250_000),
            new Seed(-1, "20:14", 41, "Envío a Sauce (Hard Back)", "transfer", "ceibo-main", "sauce-main", "rejected", -800_000),
            new Seed(-1, "10:35", 40, "Ingreso a billetera (Hard Back)", "credit", "ceibo-main", null, "completed", 3_420_000));

    /** Movimientos de cuentas fuera de la vista por defecto (front: {@code scopedMovements}). */
    private static final List<Seed> SCOPED_MOVEMENTS = List.of(
            new Seed(-1, "10:35", 39, "Ingreso a Ahorros (Hard Back)", "credit", "junco-savings", null, "completed", 1_000_000));

    private final Clock clock = Clock.system(ZONE);

    public BalanceSnapshot balances() {
        String time = now().format(HOUR);
        Map<String, WalletBalance> wallets = new LinkedHashMap<>();
        WALLET_ACCOUNTS.forEach((wallet, accounts) -> wallets.put(
                wallet,
                new WalletBalance(accounts.stream().mapToLong(ACCOUNT_BALANCES::get).sum(), time)));
        return new BalanceSnapshot(time, wallets);
    }

    public MovementHistory movements() {
        return new MovementHistory(
                now().toOffsetDateTime().withSecond(0).withNano(0).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                MOVEMENTS.stream().map(this::toMovement).toList(),
                SCOPED_MOVEMENTS.stream().map(this::toMovement).toList(),
                List.of());
    }

    public Optional<AccountBalance> accountBalance(String accountId) {
        Long cents = ACCOUNT_BALANCES.get(accountId);
        return cents == null
                ? Optional.empty()
                : Optional.of(new AccountBalance(accountId, cents, now().format(HOUR)));
    }

    public Optional<List<Movement>> accountMovements(String accountId) {
        if (!ACCOUNT_BALANCES.containsKey(accountId)) {
            return Optional.empty();
        }
        return Optional.of(Stream.concat(MOVEMENTS.stream(), SCOPED_MOVEMENTS.stream())
                .filter(seed -> seed.account().equals(accountId))
                .map(this::toMovement)
                .toList());
    }

    private Movement toMovement(Seed seed) {
        LocalDate day = now().toLocalDate().plusDays(seed.dayOffset());
        OffsetDateTime occurredAt = ZonedDateTime.of(day, LocalTime.parse(seed.time()), ZONE).toOffsetDateTime();
        return new Movement(
                "IW-%s-%04d".formatted(day.format(ID_DAY), seed.sequence()),
                seed.title(),
                seed.kind(),
                seed.account(),
                seed.destination(),
                occurredAt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                seed.status(),
                seed.cents());
    }

    private ZonedDateTime now() {
        return ZonedDateTime.now(clock).withZoneSameInstant(ZONE);
    }

    /** Movimiento semilla: {@code dayOffset} relativo a hoy (0 = hoy, -1 = ayer). */
    private record Seed(
            int dayOffset,
            String time,
            int sequence,
            String title,
            String kind,
            String account,
            String destination,
            String status,
            long cents) {
    }

    // ── Contrato de Integración 1 (formas que consumía el front antes del contrato v2) ──────────────

    /** Saldo de una billetera; {@code null} en {@link BalanceSnapshot#wallets()} = "el proveedor no respondió". */
    public record WalletBalance(long cents, String time) {
    }

    /** Tipo {@code BalanceSnapshot} del front: nombre de billetera (Sauce, Junco, Ceibo) → saldo o {@code null}. */
    public record BalanceSnapshot(String time, Map<String, WalletBalance> wallets) {
    }

    /** Tipo {@code Movement} del front. {@code destination} solo existe en transferencias. */
    public record Movement(
            String id,
            String title,
            String kind,
            String account,
            String destination,
            String occurredAt,
            String status,
            long cents) {
    }

    /** Tipo {@code MovementHistory} del front. */
    public record MovementHistory(
            String consultedAt,
            List<Movement> movements,
            List<Movement> scopedMovements,
            List<String> unavailableWallets) {
    }

    /** Saldo de una cuenta (ruta por cuenta). */
    public record AccountBalance(String accountId, long cents, String time) {
    }
}
