package com.interwallets.query.application;

import com.interwallets.query.api.QueryResponses.AccountRef;
import com.interwallets.query.api.QueryResponses.BalanceSnapshot;
import com.interwallets.query.api.QueryResponses.MovementHistory;
import java.time.Instant;
import java.util.List;

/**
 * Read model behind {@code QueryController}. Two implementations behind the switch {@code app.query.mock-enabled}:
 * the real one (consent-service + integration-service) and the in-memory mock, kept for demos and front work.
 *
 * <p>{@link CallContext} carries the user's access token and the correlation id, relayed to consent-service and
 * integration-service. The user id is the token's {@code sub}: it never comes from the request.</p>
 */
public interface QueryReader {

    List<AccountRef> accounts(CallContext context);

    BalanceSnapshot balances(CallContext context);

    /** @param from lower bound (inclusive), or {@code null}; @param to upper bound (inclusive), or {@code null} */
    MovementHistory movements(CallContext context, Instant from, Instant to);
}
