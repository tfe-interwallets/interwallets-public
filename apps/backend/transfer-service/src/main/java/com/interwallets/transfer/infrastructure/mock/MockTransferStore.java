package com.interwallets.transfer.infrastructure.mock;

import com.interwallets.transfer.api.TransferResponses.OwnTransfer;
import com.interwallets.transfer.api.TransferResponses.TransferDraft;
import com.interwallets.transfer.api.TransferResponses.TransferResult;
import com.interwallets.transfer.api.TransferResponses.TransferSnapshot;
import com.interwallets.transfer.application.TransferOperations;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * ⚠️ MOCK — INTEGRACIÓN 1. Datos de ejemplo EN MEMORIA, NO PERSISTENTES.
 * El estado vive en un Map por usuario (sub del JWT) y se pierde al reiniciar el servicio.
 * No usa base de datos (las entidades JPA TransferOrder/TransferLeg/IdempotencyRecord no se tocan)
 * ni proveedores reales: no hay débito/crédito en billeteras. Reemplazar por la implementación real.
 * SOLO CAMINO FELIZ: no simula respuestas parciales, caídas de proveedor ni fallas forzadas.
 *
 * <p>Semilla por usuario: los saldos de {@code walletBalances} y las 5 transferencias de
 * {@code exampleTransferHistory} del front, con fechas relativas a hoy (2026-12-01 del front = hoy).</p>
 *
 * <p>Reglas del mock:</p>
 * <ul>
 *   <li>Enviar: si el monto supera el saldo de origen queda {@code rejected} con rechazo {@code balance}
 *       (regla de negocio, no escenario). Si no, queda {@code completed}: debita origen y acredita destino.</li>
 *   <li>Idempotencia: el mismo {@code Idempotency-Key} devuelve la misma transferencia sin volver a debitar.</li>
 *   <li>Consultar estado: una transferencia {@code pending} pasa a {@code completed} y acredita el destino
 *       (permite probar "Consultar estado" con la pendiente sembrada).</li>
 * </ul>
 *
 * <p>[ESCENARIO-DESACTIVADO] Escenarios del mock del front que este mock NO implementa:</p>
 * <ul>
 *   <li>{@code ?scenario=empty} (historial vacío) y {@code ?scenario=single} (una sola cuenta, sin destino).</li>
 *   <li>{@code outcome} / {@code ?result=} al enviar: el cliente elegía completed|pending|rejected.</li>
 *   <li>{@code ?verification=} al consultar estado: el cliente elegía cómo se resolvía la pendiente
 *       (incluido el rechazo por proveedor, que devolvía el dinero al origen).</li>
 * </ul>
 */
@Component
@ConditionalOnProperty(name = "app.transfer.mock-enabled", havingValue = "true", matchIfMissing = true)
public class MockTransferStore implements TransferOperations {

    private static final Logger log = LoggerFactory.getLogger(MockTransferStore.class);
    private static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final DateTimeFormatter ID_DAY = DateTimeFormatter.ofPattern("yyMMdd");
    private static final int FIRST_NEW_SEQUENCE = 45;

    /** Saldos iniciales por cuenta, en centavos (front: {@code walletBalances}). */
    private static final Map<String, Long> SEED_BALANCES = new LinkedHashMap<>();

    /** Cuenta → nombre de billetera, para el título "Envío a {billetera}". */
    private static final Map<String, String> ACCOUNT_WALLETS = Map.of(
            "sauce-main", "Sauce (Hard Back)",
            "junco-main", "Junco (Hard Back)",
            "junco-savings", "Junco (Hard Back)",
            "ceibo-main", "Ceibo (Hard Back)");

    static {
        SEED_BALANCES.put("sauce-main", 5_840_000L);
        SEED_BALANCES.put("junco-main", 2_440_000L);
        SEED_BALANCES.put("junco-savings", 1_000_000L);
        SEED_BALANCES.put("ceibo-main", 3_260_000L);
    }

    /** Historial semilla (front: {@code exampleTransferHistory}). {@code dayOffset}: 0 = hoy, -1 = ayer. */
    private static final List<Seed> SEED_HISTORY = List.of(
            new Seed(0, "12:08", 42, "sauce-main", "junco-savings", 1_250_000, "pending"),
            new Seed(-1, "20:14", 38, "ceibo-main", "sauce-main", 800_000, "rejected"),
            new Seed(-3, "10:26", 36, "junco-main", "ceibo-main", 540_000, "completed"),
            new Seed(-4, "15:42", 33, "ceibo-main", "sauce-main", 625_000, "completed"),
            new Seed(-6, "17:31", 29, "sauce-main", "junco-main", 310_000, "completed"));

    /** ⚠️ Estado en memoria por usuario (sub del JWT). Se pierde al reiniciar. */
    private final Map<String, UserState> states = new ConcurrentHashMap<>();

    @EventListener(ApplicationReadyEvent.class)
    void warnMockActive() {
        log.warn("MOCK activo: transfer-service responde datos en memoria no persistentes (Integración 1)");
    }

    @Override
    public TransferSnapshot snapshot(String userId) {
        UserState state = state(userId);
        synchronized (state) {
            return state.snapshot();
        }
    }

    @Override
    public TransferResult send(String userId, String idempotencyKey, TransferDraft draft) {
        if (!SEED_BALANCES.containsKey(draft.account()) || !SEED_BALANCES.containsKey(draft.destination())) {
            throw new UnknownAccountException();
        }

        UserState state = state(userId);
        synchronized (state) {
            String previousId = state.tokens.get(idempotencyKey);
            if (previousId != null) {
                return new TransferResult(state.snapshot(), state.find(previousId).orElseThrow());
            }
            long balance = state.balances.get(draft.account());
            long cents = draft.cents();
            String status = cents > balance ? "rejected" : "completed";
            ZonedDateTime now = ZonedDateTime.now(ZONE).withNano(0);
            OwnTransfer transfer = transfer(
                    "IW-%s-%04d".formatted(now.format(ID_DAY), state.nextSequence++),
                    now,
                    draft.account(),
                    draft.destination(),
                    cents,
                    status,
                    "rejected".equals(status) ? "balance" : null);
            if ("completed".equals(status)) {
                state.balances.merge(draft.account(), -cents, Long::sum);
                state.balances.merge(draft.destination(), cents, Long::sum);
            }
            state.history.addFirst(transfer);
            state.tokens.put(idempotencyKey, transfer.id());
            return new TransferResult(state.snapshot(), transfer);
        }
    }

    /** Consulta el estado de una transferencia; vacío si no existe para ese usuario. */
    @Override
    public Optional<TransferResult> check(String userId, String transferId) {
        UserState state = state(userId);
        synchronized (state) {
            Optional<OwnTransfer> found = state.find(transferId);
            if (found.isEmpty()) {
                return Optional.empty();
            }
            OwnTransfer transfer = found.get();
            if ("pending".equals(transfer.status())) {
                transfer = transfer.withStatus("completed", null);
                state.balances.merge(transfer.destination(), transfer.cents(), Long::sum);
                OwnTransfer resolved = transfer;
                state.history.replaceAll(item -> item.id().equals(resolved.id()) ? resolved : item);
            }
            return Optional.of(new TransferResult(state.snapshot(), transfer));
        }
    }

    private UserState state(String userId) {
        return states.computeIfAbsent(userId, ignored -> UserState.seeded());
    }

    private static OwnTransfer transfer(
            String id,
            ZonedDateTime occurredAt,
            String account,
            String destination,
            long cents,
            String status,
            String rejection) {
        return new OwnTransfer(
                id,
                "Envío a " + ACCOUNT_WALLETS.get(destination),
                "transfer",
                account,
                destination,
                occurredAt.toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                status,
                cents,
                rejection);
    }

    private static final class UserState {
        private final Map<String, Long> balances = new LinkedHashMap<>(SEED_BALANCES);
        private final List<OwnTransfer> history = new ArrayList<>();
        private final Map<String, String> tokens = new HashMap<>();
        private int nextSequence = FIRST_NEW_SEQUENCE;

        static UserState seeded() {
            UserState state = new UserState();
            LocalDate today = LocalDate.now(ZONE);
            for (Seed seed : SEED_HISTORY) {
                LocalDate day = today.plusDays(seed.dayOffset());
                state.history.add(transfer(
                        "IW-%s-%04d".formatted(day.format(ID_DAY), seed.sequence()),
                        ZonedDateTime.of(day, LocalTime.parse(seed.time()), ZONE),
                        seed.account(),
                        seed.destination(),
                        seed.cents(),
                        seed.status(),
                        "rejected".equals(seed.status()) ? "provider" : null));
            }
            return state;
        }

        TransferSnapshot snapshot() {
            return new TransferSnapshot(new LinkedHashMap<>(balances), List.copyOf(history));
        }

        Optional<OwnTransfer> find(String id) {
            return history.stream().filter(item -> item.id().equals(id)).findFirst();
        }
    }

    private record Seed(
            int dayOffset, String time, int sequence, String account, String destination, long cents, String status) {
    }
}
