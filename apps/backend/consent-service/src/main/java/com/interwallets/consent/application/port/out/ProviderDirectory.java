package com.interwallets.consent.application.port.out;

import com.interwallets.consent.application.model.ProviderInfo;
import java.util.List;
import java.util.Optional;

/** Providers that a user can link. */
public interface ProviderDirectory {

    /** Resolve the holder only for a catalog account owned by this subject. */
    Optional<String> holder(String subject, String provider, String externalAccountId);

    /** Every provider, in display order. */
    List<ProviderInfo> all();

    /** @throws UnknownProviderException when {@code code} is not a known provider */
    ProviderInfo require(String code);
}
