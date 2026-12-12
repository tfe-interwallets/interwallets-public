package com.interwallets.consent.application.port.out;

import com.interwallets.consent.application.model.ProviderInfo;
import java.util.List;

/** Providers that a user can link. */
public interface ProviderDirectory {

    /** Every provider, in display order. */
    List<ProviderInfo> all();

    /** @throws UnknownProviderException when {@code code} is not a known provider */
    ProviderInfo require(String code);
}
