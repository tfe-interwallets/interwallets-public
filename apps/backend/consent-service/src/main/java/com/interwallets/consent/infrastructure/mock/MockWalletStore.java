package com.interwallets.consent.infrastructure.mock;

import com.interwallets.consent.api.mock.WalletResponses.WalletConnection;
import com.interwallets.consent.api.mock.WalletResponses.WalletSnapshot;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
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
 * No usa base de datos (las entidades JPA ProviderLink/Consent/LinkedAccount no se tocan) ni proveedores
 * reales: vincular no abre ningún flujo de consentimiento. Reemplazar por la implementación real.
 * SOLO CAMINO FELIZ: no simula respuestas parciales, caídas de proveedor ni fallas forzadas.
 *
 * <p>Semilla por usuario: Sauce, Junco y Ceibo vinculadas ({@code linked}) con TODAS sus cuentas
 * (Junco tiene principal y ahorros). Saldos de {@code walletBalances} del front.</p>
 *
 * <p>Transiciones (las mismas que el mock MSW del front): {@code link} solo si el proveedor no está en la lista,
 * {@code revoke} solo si está {@code linked}, {@code reactivate} solo si está {@code revoked}.</p>
 *
 * <p>[ESCENARIO-DESACTIVADO] Escenarios del mock del front que este mock NO implementa:</p>
 * <ul>
 *   <li>{@code ?scenario=empty} (sin billeteras), {@code ?scenario=partial} (Junco sin respuesta) y
 *       {@code ?scenario=error} (503 al listar); {@code ?refresh=1} era lo que los "recuperaba".</li>
 *   <li>{@code ?fail=link|revoke|reactivate} y {@code ?demo=link-error|revoke-error|reauthorize-error}:
 *       la operación fallaba una vez con 503.</li>
 *   <li>{@code ?accounts=all}: antes mostraba solo la primera cuenta de cada proveedor salvo este flag;
 *       ahora siempre se devuelven todas las cuentas.</li>
 * </ul>
 *
 * <p>[MOCK-DESACTIVADO cuando app.consent.mock-enabled=false] La implementación persistente es
 * {@code ProviderLinkService} ({@code /api/consent/providers}). Este mock no se borra: se apaga con
 * {@code CONSENT_MOCK_ENABLED=false} cuando el front migre al contrato nuevo.</p>
 */
@Component
@ConditionalOnProperty(name = "app.consent.mock-enabled", havingValue = "true")
public class MockWalletStore {

    private static final Logger log = LoggerFactory.getLogger(MockWalletStore.class);
    private static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");

    /** Catálogo de proveedores y cuentas (front: {@code movementWallets}). */
    private static final Map<String, List<String>> PROVIDER_ACCOUNTS = new LinkedHashMap<>();

    /** Saldos por cuenta, en centavos (front: {@code walletBalances}). */
    private static final Map<String, Long> ACCOUNT_BALANCES = new LinkedHashMap<>();

    static {
        PROVIDER_ACCOUNTS.put("sauce", List.of("sauce-main"));
        PROVIDER_ACCOUNTS.put("junco", List.of("junco-main", "junco-savings"));
        PROVIDER_ACCOUNTS.put("ceibo", List.of("ceibo-main"));
        ACCOUNT_BALANCES.put("sauce-main", 5_840_000L);
        ACCOUNT_BALANCES.put("junco-main", 2_440_000L);
        ACCOUNT_BALANCES.put("junco-savings", 1_000_000L);
        ACCOUNT_BALANCES.put("ceibo-main", 3_260_000L);
    }

    /** ⚠️ Estado en memoria por usuario (sub del JWT): proveedor → conexión. Se pierde al reiniciar. */
    private final Map<String, Map<String, WalletConnection>> states = new ConcurrentHashMap<>();

    @EventListener(ApplicationReadyEvent.class)
    void warnMockActive() {
        log.warn("MOCK activo: consent-service responde datos en memoria no persistentes (Integración 1)");
    }

    public static boolean isKnownProvider(String provider) {
        return PROVIDER_ACCOUNTS.containsKey(provider);
    }

    public WalletSnapshot snapshot(String userId) {
        Map<String, WalletConnection> connections = state(userId);
        synchronized (connections) {
            return snapshot(connections);
        }
    }

    /**
     * Applies {@code link}, {@code revoke} or {@code reactivate}. Empty when the provider is unknown or the
     * transition is not allowed from the current status (the controller answers 409).
     */
    public Optional<WalletSnapshot> change(String userId, String provider, String operation) {
        if (!isKnownProvider(provider)) {
            return Optional.empty();
        }
        Map<String, WalletConnection> connections = state(userId);
        synchronized (connections) {
            WalletConnection entry = connections.get(provider);
            boolean allowed = switch (operation) {
                case "link" -> entry == null;
                case "revoke" -> entry != null && "linked".equals(entry.status());
                case "reactivate" -> entry != null && "revoked".equals(entry.status());
                default -> false;
            };
            if (!allowed) {
                return Optional.empty();
            }
            String status = "revoke".equals(operation) ? "revoked" : "linked";
            List<String> accounts = entry != null ? entry.accounts() : PROVIDER_ACCOUNTS.get(provider);
            connections.put(provider, new WalletConnection(provider, status, accounts));
            return Optional.of(snapshot(connections));
        }
    }

    private Map<String, WalletConnection> state(String userId) {
        return states.computeIfAbsent(userId, ignored -> {
            Map<String, WalletConnection> seeded = new LinkedHashMap<>();
            PROVIDER_ACCOUNTS.forEach((provider, accounts) ->
                    seeded.put(provider, new WalletConnection(provider, "linked", accounts)));
            return seeded;
        });
    }

    private static WalletSnapshot snapshot(Map<String, WalletConnection> connections) {
        Map<String, Long> balances = new LinkedHashMap<>();
        connections.values().forEach(connection ->
                connection.accounts().forEach(account -> balances.put(account, ACCOUNT_BALANCES.get(account))));
        return new WalletSnapshot(
                List.copyOf(connections.values()),
                List.of(),
                ZonedDateTime.now(ZONE).format(HOUR),
                balances);
    }
}
