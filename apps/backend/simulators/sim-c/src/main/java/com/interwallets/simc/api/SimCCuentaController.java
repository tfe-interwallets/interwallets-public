package com.interwallets.simc.api;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.interwallets.simc.infrastructure.control.SimControlState;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Contract C: {@code /api/cuentas}, Spanish field names, amounts in minor units as strings and
 * local dates formatted {@code dd/MM/yyyy}.
 */
@RestController
@RequestMapping("/api/cuentas")
public class SimCCuentaController {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final LocalDate STALE_DATE = LocalDate.of(2025, 1, 1);

    private final JdbcTemplate jdbcTemplate;
    private final SimControlState controlState;

    public SimCCuentaController(JdbcTemplate jdbcTemplate, SimControlState controlState) {
        this.jdbcTemplate = jdbcTemplate;
        this.controlState = controlState;
    }

    @GetMapping
    public Map<String, Object> cuentas() {
        List<Map<String, Object>> cuentas = jdbcTemplate.query(
                "SELECT numero, titular_ref, moneda FROM cuenta ORDER BY numero",
                (rs, rowNum) -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("numero", rs.getString("numero"));
                    item.put("titular", rs.getString("titular_ref"));
                    item.put("moneda", rs.getString("moneda"));
                    return item;
                });
        if (controlState.isIncomplete() && !cuentas.isEmpty()) {
            cuentas.get(0).remove("numero");
        }
        return Map.of("cuentas", cuentas, "total", cuentas.size());
    }

    @GetMapping("/{numero}/saldo")
    public Map<String, Object> saldo(@PathVariable String numero) {
        Map<String, Object> row = jdbcTemplate.queryForMap(
                """
                SELECT s.saldo_centavos, s.actualizado_en, c.moneda
                FROM saldo_cuenta s
                JOIN cuenta c ON c.numero = s.numero
                WHERE s.numero = ?
                """,
                numero);
        LocalDate updated = controlState.isStaleData()
                ? STALE_DATE
                : ((java.sql.Date) row.get("actualizado_en")).toLocalDate();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("numero", numero);
        if (!controlState.isIncomplete()) {
            body.put("saldoDisponible", String.valueOf(((Number) row.get("saldo_centavos")).longValue()));
        }
        body.put("moneda", row.get("moneda"));
        body.put("actualizado", DATE_FORMAT.format(updated));
        return body;
    }

    @GetMapping("/{numero}/movimientos")
    public Map<String, Object> movimientos(
            @PathVariable String numero,
            @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") LocalDate hasta,
            @RequestParam(defaultValue = "0") int desdeIndice,
            @RequestParam(defaultValue = "20") int tamano) {
        java.sql.Date desdeSql = desde == null ? null : java.sql.Date.valueOf(desde);
        java.sql.Date hastaSql = hasta == null ? null : java.sql.Date.valueOf(hasta);
        List<Map<String, Object>> movimientos = jdbcTemplate.query(
                """
                SELECT movimiento, importe_centavos, moneda, tipo, fecha, detalle
                FROM movimiento_cuenta
                WHERE numero = ?
                  AND (CAST(? AS date) IS NULL OR fecha >= CAST(? AS date))
                  AND (CAST(? AS date) IS NULL OR fecha <= CAST(? AS date))
                ORDER BY fecha DESC, movimiento
                OFFSET ? LIMIT ?
                """,
                (rs, rowNum) -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("movimiento", rs.getString("movimiento"));
                    item.put("importe", String.valueOf(rs.getLong("importe_centavos")));
                    item.put("moneda", rs.getString("moneda"));
                    item.put("tipo", rs.getString("tipo"));
                    item.put("fecha", DATE_FORMAT.format(rs.getDate("fecha").toLocalDate()));
                    item.put("detalle", rs.getString("detalle"));
                    return item;
                },
                numero, desdeSql, desdeSql, hastaSql, hastaSql, desdeIndice, tamano);
        if (controlState.isIncomplete() && !movimientos.isEmpty()) {
            // RF-39/RNF-13 probe: omit a required field so the consumer must not present it as complete.
            movimientos.get(0).remove("importe");
        }
        Long total = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM movimiento_cuenta WHERE numero = ?", Long.class, numero);
        return Map.of(
                "numero", numero,
                "movimientos", movimientos,
                "pagina", Map.of("desdeIndice", desdeIndice, "tamano", tamano,
                        "total", total == null ? 0 : total));
    }

    @PostMapping("/{numero}/debito")
    public Map<String, Object> debito(
            @PathVariable String numero, @RequestBody SimCOperationRequest request) {
        return applyOperation(numero, request, "DEBITO");
    }

    @PostMapping("/{numero}/credito")
    public Map<String, Object> credito(
            @PathVariable String numero, @RequestBody SimCOperationRequest request) {
        return applyOperation(numero, request, "CREDITO");
    }

    private Map<String, Object> applyOperation(
            String numero, SimCOperationRequest request, String tipo) {
        long delta = tipo.equals("CREDITO") ? request.importeCentavos() : -request.importeCentavos();
        int updated = jdbcTemplate.update(
                """
                UPDATE saldo_cuenta
                SET saldo_centavos = saldo_centavos + ?, actualizado_en = current_date
                WHERE numero = ? AND (? = 'CREDITO' OR saldo_centavos >= ?)
                """,
                delta, numero, tipo, request.importeCentavos());
        if (updated == 0) {
            return Map.of("estado", "RECHAZADO", "motivo", "SALDO_INSUFICIENTE_O_CUENTA_INEXISTENTE");
        }
        String referencia = "C-" + tipo.substring(0, 3) + "-" + UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO movimiento_cuenta
                    (movimiento, numero, importe_centavos, moneda, tipo, fecha, detalle)
                VALUES (?, ?, ?, ?, ?, current_date, ?)
                """,
                referencia, numero, request.importeCentavos(), request.moneda(), tipo, request.referencia());
        return Map.of("referencia", referencia, "estado", "ACEPTADO");
    }

    @ExceptionHandler(EmptyResultDataAccessException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, Object> noEncontrado() {
        return Map.of("error", "cuenta_no_encontrada");
    }
}
