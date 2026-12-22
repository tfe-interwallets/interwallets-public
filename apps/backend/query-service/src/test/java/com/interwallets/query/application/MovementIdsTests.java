package com.interwallets.query.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.SecureRandom;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class MovementIdsTests {
    @Test
    void stableAcrossInstancesButScopedToProviderLinkMovementAndKey() {
        String key = System.getenv("QUERY_MOVEMENT_KEY");
        MovementIds ids = new MovementIds(key);
        LinkedAccount account = link("one", "sim-a");
        String external = "OPEN-A-0001";
        String id = ids.publicId(account, external);
        assertThat(id).matches("[A-Za-z0-9_-]{43}")
                .isEqualTo(new MovementIds(key).publicId(account, external))
                .isNotEqualTo(ids.publicId(link("two", "sim-a"), external))
                .isNotEqualTo(ids.publicId(link("one", "sim-b"), external))
                .isNotEqualTo(ids.publicId(account, "different"))
                .isNotEqualTo(new MovementIds(HexFormat.of().formatHex(new SecureRandom().generateSeed(32)))
                        .publicId(account, external));
    }

    @Test
    void rejectsMissingOrMalformedKeys() {
        for (String key : new String[]{null, "", "ab", "z".repeat(64)}) {
            assertThatThrownBy(() -> new MovementIds(key)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    private LinkedAccount link(String id, String provider) {
        return new LinkedAccount(id, "A-0001", provider, "Wallet", "ARS", "****0001");
    }
}
