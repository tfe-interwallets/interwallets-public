package com.interwallets.transfer.infrastructure.client;

import com.interwallets.transfer.application.port.TransferAccounts;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.client.RestClient;

public class ConsentAccounts implements TransferAccounts {
    private final RestClient client;
    private final ServiceIdentity identity;

    public ConsentAccounts(RestClient client, ServiceIdentity identity) {
        this.client = client;
        this.identity = identity;
    }

    public record Linked(UUID id, String providerCode, String externalAccountId, String currency, String maskedRef) {
        public Account account() {
            return new Account(providerCode, externalAccountId, currency, null);
        }
    }

    private record Decision(boolean active, String providerCode, String externalAccountId, String currency, String holder) {
    }

    public List<Linked> list(String subject) {
        var user = ServiceIdentity.user();
        if (!subject.equals(user.getSubject())) {
            throw new AccessDeniedException("invalid_subject");
        }
        Linked[] links = client.get().uri("/internal/consent/accounts?scope=TRANSFER")
                .headers(h -> h.setBearerAuth(user.getTokenValue())).retrieve().body(Linked[].class);
        return links == null ? List.of() : Arrays.asList(links);
    }

    @Override
    public Optional<Account> authorizedAccount(String subject, UUID id) {
        return list(subject).stream().filter(link -> link.id().equals(id)).map(Linked::account).findFirst();
    }

    @Override
    public Optional<Account> verify(String subject, UUID id, UUID orderId) {
        var result = client.post().uri("/internal/consent/verify")
                .headers(h -> h.setBearerAuth(identity.token()))
                .body(Map.of("subject", subject, "linkedAccountId", id, "orderId", orderId))
                .retrieve().body(Decision.class);
        if (result == null || !result.active() || result.holder() == null || result.holder().isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new Account(result.providerCode(), result.externalAccountId(), result.currency(), result.holder()));
    }
}
