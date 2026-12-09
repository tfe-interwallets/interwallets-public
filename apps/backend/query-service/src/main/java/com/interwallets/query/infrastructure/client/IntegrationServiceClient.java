package com.interwallets.query.infrastructure.client;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.Movement;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Client stub for integration-service (balances and movements).
 *
 * <p>TODO: call {@code lb://integration-service} through a load-balanced {@code RestClient},
 * propagating the incoming Bearer token and the correlation id.</p>
 */
@Component
public class IntegrationServiceClient {

    private static final Logger log = LoggerFactory.getLogger(IntegrationServiceClient.class);

    public List<Balance> balances(String externalAccountId) {
        log.trace("TODO: fetch balances for account {} from integration-service", externalAccountId);
        return List.of();
    }

    public List<Movement> movements(String externalAccountId) {
        log.trace("TODO: fetch movements for account {} from integration-service", externalAccountId);
        return List.of();
    }
}
