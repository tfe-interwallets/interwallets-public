package com.interwallets.query.application;

import java.util.List;

/** Port to consent-service: the accounts the user may read now (RF-05, T-18). */
public interface ConsentAccounts {

    /** @throws DownstreamUnavailableException when consent-service does not answer */
    List<LinkedAccount> activeAccounts(CallContext context);
}
