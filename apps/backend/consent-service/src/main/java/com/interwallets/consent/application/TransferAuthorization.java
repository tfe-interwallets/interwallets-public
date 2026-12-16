package com.interwallets.consent.application;

import com.interwallets.consent.application.port.out.ProviderDirectory;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class TransferAuthorization {
    private final ProviderLinkService links;

    private final ProviderDirectory directory;

    public TransferAuthorization(ProviderLinkService links, ProviderDirectory directory) {
        this.directory = directory;
        this.links = links;
    }

    public record Decision(boolean active, String providerCode, String externalAccountId, String currency, String holder) {
    }

    public Decision verify(String subject, UUID linkedAccountId, UUID orderId) {
        if (subject == null || subject.isBlank() || linkedAccountId == null || orderId == null) {
            return new Decision(false, null, null, null, null);
        }
        return links.transferAccount(subject, linkedAccountId)
                .flatMap(account -> directory.holder(subject, account.providerCode(), account.externalAccountId())
                        .map(holder -> new Decision(true, account.providerCode(), account.externalAccountId(),
                                account.currency(), holder)))
                .orElseGet(() -> new Decision(false, null, null, null, null));
    }
}
