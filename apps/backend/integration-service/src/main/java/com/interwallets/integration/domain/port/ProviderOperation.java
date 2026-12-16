package com.interwallets.integration.domain.port;

import java.util.UUID;

public record ProviderOperation(String account, String holder, UUID reference, String kind,
        long cents, String currency, UUID originalDebit, UUID orderId) {
}
