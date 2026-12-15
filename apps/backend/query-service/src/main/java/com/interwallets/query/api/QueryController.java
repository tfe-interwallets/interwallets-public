package com.interwallets.query.api;

import com.interwallets.query.api.QueryResponses.AccountRef;
import com.interwallets.query.api.QueryResponses.BalanceSnapshot;
import com.interwallets.query.api.QueryResponses.MovementHistory;
import com.interwallets.query.application.CallContext;
import com.interwallets.query.application.QueryReader;
import java.time.Instant;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Read endpoints consumed by the web BFF ({@code /api/bff/*}), contract v2 ({@link QueryResponses}).
 *
 * <p>The data comes from {@link QueryReader}: the real composition of consent-service and integration-service, or the
 * in-memory mock when {@code app.query.mock-enabled=true}. The user is always the token's {@code sub}; the token is
 * relayed to the services behind.</p>
 *
 * <p>BP-10: the former {@code /accounts/{id}/balance} and {@code /accounts/{id}/movements} read every account to
 * return one and no screen used them; the aggregated endpoints below are the contract.</p>
 */
@RestController
public class QueryController {

    private final QueryReader reader;

    public QueryController(QueryReader reader) {
        this.reader = reader;
    }

    @GetMapping("/api/queries/accounts")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public List<AccountRef> accounts(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = CallContext.CORRELATION_ID, required = false) String correlationId) {
        // Before Integración 3 this did UUID.fromString(jwt.getSubject()): the sub is an opaque string, not a UUID.
        return reader.accounts(context(jwt, correlationId));
    }

    /** Balance per account and totals per currency and balance type (RF-09, RF-10, RF-18). */
    @GetMapping("/api/queries/balances")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public BalanceSnapshot balances(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = CallContext.CORRELATION_ID, required = false) String correlationId) {
        return reader.balances(context(jwt, correlationId));
    }

    /**
     * Movements of every linked account in one view (RF-11, RF-12), optionally bounded by {@code from}/{@code to}
     * (ISO-8601 instants, inclusive). integration-service already accepts the same range (BP-05).
     */
    @GetMapping("/api/queries/movements")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public MovementHistory movements(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = CallContext.CORRELATION_ID, required = false) String correlationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_range");
        }
        return reader.movements(context(jwt, correlationId), from, to);
    }

    private static CallContext context(Jwt jwt, String correlationId) {
        return new CallContext(jwt.getTokenValue(), correlationId);
    }
}
