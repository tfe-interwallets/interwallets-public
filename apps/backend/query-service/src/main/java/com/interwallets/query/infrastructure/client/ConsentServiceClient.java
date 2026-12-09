package com.interwallets.query.infrastructure.client;

import com.interwallets.common.model.Account;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Client stub for consent-service (linked accounts, consents).
 *
 * <p>TODO: call {@code lb://consent-service} through a load-balanced {@code RestClient},
 * propagating the incoming Bearer token and the correlation id.</p>
 */
@Component
public class ConsentServiceClient {

    private static final Logger log = LoggerFactory.getLogger(ConsentServiceClient.class);

    public List<Account> linkedAccounts(UUID userId) {
        log.trace("TODO: fetch linked accounts for user {} from consent-service", userId);
        return List.of();
    }
}
