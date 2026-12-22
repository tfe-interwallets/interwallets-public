package com.interwallets.consent.application.port.out;

import com.interwallets.consent.domain.consent.ConsentScope;
import com.interwallets.consent.domain.link.ProviderLink;

public interface ConsentAudit {
    void record(ProviderLink link, String action, ConsentScope scope, String outcome);
}
