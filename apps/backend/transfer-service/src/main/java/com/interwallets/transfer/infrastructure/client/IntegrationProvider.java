package com.interwallets.transfer.infrastructure.client;

import com.interwallets.transfer.application.TransferValidationException;
import com.interwallets.transfer.application.TransferValidationException.Reason;
import com.interwallets.transfer.application.port.TransferProvider;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.ProviderResult;
import com.interwallets.transfer.application.port.TransferAccounts.Account;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

public class IntegrationProvider implements TransferProvider {
    private static final String PATH = "/internal/integration/providers/{provider}/accounts/{account}/operations";
    private final RestClient client;
    private final ServiceIdentity identity;
    private final OperationGrantIssuer grants;

    public IntegrationProvider(RestClient client, ServiceIdentity identity, OperationGrantIssuer grants) {
        this.client = client;
        this.identity = identity;
        this.grants = grants;
    }

    public record Request(String account, String holder, UUID reference, String kind, long cents,
            String currency, UUID originalDebit, UUID orderId) {
    }

    private record Response(String status, String receipt, String rejection) {
    }

    private record Balance(String providerCode, String externalAccountId, String currency,
            BigDecimal amount, String type) {
    }

    @Override
    public void validateTransfer(Account source, Account destination, BigDecimal amount) {
        var supported = java.util.Set.of("sim-a", "sim-b");
        if (!supported.contains(source.provider()) || !supported.contains(destination.provider())) {
            throw new TransferValidationException(Reason.UNSUPPORTED_PROVIDER);
        }
        var balances = client.get().uri("/internal/integration/providers/{provider}/accounts/{account}/balances",
                        source.provider(), source.externalId())
                .headers(h -> h.setBearerAuth(ServiceIdentity.user().getTokenValue()))
                .retrieve().body(Balance[].class);
        if (balances == null || balances.length != 1 || balances[0] == null) {
            throw new TransferValidationException(Reason.BALANCE_UNAVAILABLE);
        }
        var balance = balances[0];
        // Only simulator B uses its single ledger balance as the atomic debit limit.
        String required = source.provider().equals("sim-b") ? "LEDGER" : "AVAILABLE";
        if (!source.provider().equals(balance.providerCode()) || !source.externalId().equals(balance.externalAccountId())
                || !source.currency().equals(balance.currency()) || !required.equals(balance.type())
                || balance.amount() == null) {
            throw new TransferValidationException(Reason.BALANCE_UNAVAILABLE);
        }
        if (balance.amount().compareTo(amount) < 0) {
            throw new TransferValidationException(Reason.INSUFFICIENT_FUNDS);
        }
    }

    @Override
    public PreparedWrite prepare(Operation op) {
        var account = op.account();
        String kind = op.type() == LegType.COMPENSATION ? "REFUND" : op.type().name();
        var body = new Request(account.externalId(), account.holder(), op.reference(), kind,
                op.amount().movePointRight(2).longValueExact(), account.currency(), op.originalDebit(), op.orderId());
        String token;
        try {
            token = op.type() == LegType.DEBIT ? ServiceIdentity.user().getTokenValue() : identity.token();
        } catch (RestClientException | AccessDeniedException ex) {
            throw new PreparationUnavailableException(ex);
        }
        long expires = Instant.now().getEpochSecond() + 60;
        var request = client.post().uri(PATH, account.provider(), account.externalId())
                .header("X-Grant-Expires", Long.toString(expires))
                .header("X-Operation-Grant", grants.sign(account.provider(), body, expires))
                .body(body);
        return () -> send(request, token, op.correlationId(), op.type() == LegType.DEBIT);
    }

    @Override
    public ProviderResult lookup(Operation op) {
        var account = op.account();
        return send(client.get().uri(PATH + "/{reference}?orderId={order}&holder={holder}",
                account.provider(), account.externalId(), op.reference(), op.orderId(), account.holder()),
                identity.token(), op.correlationId(), false);
    }

    private ProviderResult send(RestClient.RequestHeadersSpec<?> request, String token, UUID correlation, boolean debit) {
        try {
            var result = request.headers(h -> h.setBearerAuth(token))
                    .header("X-Correlation-Id", correlation.toString()).retrieve().body(Response.class);
            if (debit && result != null && "NOT_DISPATCHED".equals(result.status())
                    && "recent_otp_required".equals(result.rejection()) && result.receipt() == null) {
                throw new ReconfirmationRequiredException();
            }
            if (result != null && "CONFIRMED".equals(result.status())
                    && result.receipt() != null && !result.receipt().isBlank()) {
                return ProviderResult.confirmed(result.receipt());
            }
            if (result != null && "FAILED".equals(result.status())
                    && ("provider".equals(result.rejection()) || "balance".equals(result.rejection()))) {
                return ProviderResult.rejected(result.rejection());
            }
        } catch (RestClientException ex) {
            return ProviderResult.unknown();
        }
        return ProviderResult.unknown();
    }
}
