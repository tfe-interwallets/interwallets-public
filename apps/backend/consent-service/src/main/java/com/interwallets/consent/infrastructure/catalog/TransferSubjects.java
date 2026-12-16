package com.interwallets.consent.infrastructure.catalog;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Maps verified Keycloak subjects to synthetic portfolios. Permissions still come from the token. */
@Component
final class TransferSubjects {

    enum Portfolio { PRIMARY, SECONDARY, READER, UNKNOWN }

    private final Map<String, Portfolio> portfolios;

    TransferSubjects(@Value("${app.transfer.integrated:false}") boolean integrated,
                     @Value("${TRANSFER_PRIMARY_SUBJECT:}") String primary,
                     @Value("${TRANSFER_SECONDARY_SUBJECT:}") String secondary,
                     @Value("${TRANSFER_READER_SUBJECT:}") String reader) {
        if (!integrated) {
            portfolios = Map.of();
            return;
        }

        Map<String, Portfolio> configured = new HashMap<>();
        register(configured, primary, Portfolio.PRIMARY);
        if (!secondary.isEmpty()) {
            register(configured, secondary, Portfolio.SECONDARY);
        }
        if (!reader.isEmpty()) {
            register(configured, reader, Portfolio.READER);
        }
        portfolios = Map.copyOf(configured);
    }

    Portfolio resolve(String subject) {
        return subject == null ? Portfolio.UNKNOWN : portfolios.getOrDefault(subject, Portfolio.UNKNOWN);
    }

    private static void register(Map<String, Portfolio> configured, String subject, Portfolio portfolio) {
        if (!isCanonicalUuid(subject)) {
            throw new IllegalArgumentException("Expected a canonical Keycloak UUID for " + portfolio);
        }
        if (configured.putIfAbsent(subject, portfolio) != null) {
            throw new IllegalArgumentException("Duplicate Keycloak subject for " + portfolio);
        }
    }

    private static boolean isCanonicalUuid(String subject) {
        try {
            return UUID.fromString(subject).toString().equals(subject);
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }
}
