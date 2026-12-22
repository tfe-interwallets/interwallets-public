package com.interwallets.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ReferenceKeyTests {

    private static final String HEX_KEY = "0".repeat(63) + "1";

    @Test
    void rejectsMissingOrMalformedKeys() {
        for (String value : Arrays.asList(null, "", "ab", "0".repeat(63), "g".repeat(64))) {
            assertThatThrownBy(() -> new ReferenceKey(value))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void derivesStableSeparatedKeys() {
        ReferenceKey key = new ReferenceKey(HEX_KEY);

        assertThat(key.derive("consent/encryption/v1"))
                .hasSize(32)
                .containsExactly(new ReferenceKey(HEX_KEY).derive("consent/encryption/v1"));
        assertThat(key.derive("consent/encryption/v1"))
                .isNotEqualTo(key.derive("transfer/encryption/v1"));
    }

    @Test
    void fingerprintsAreStableAndScopedToContextAndValue() {
        ReferenceKey key = new ReferenceKey(HEX_KEY);
        String fingerprint = key.fingerprint("consent/link-1", "account-1234");

        assertThat(fingerprint)
                .matches("[0-9a-f]{64}")
                .isEqualTo(new ReferenceKey(HEX_KEY).fingerprint("consent/link-1", "account-1234"))
                .isNotEqualTo(key.fingerprint("consent/link-2", "account-1234"))
                .isNotEqualTo(key.fingerprint("consent/link-1", "account-5678"));
    }

    @Test
    void verifiesTheDatabaseMarkerAndRejectsAMismatchedKey() {
        ReferenceKey key = new ReferenceKey(HEX_KEY);

        key.verify("consent", key.derive("consent/check/v1"));

        assertThatThrownBy(() -> new ReferenceKey("fedcba9876543210".repeat(4))
                .verify("consent", key.derive("consent/check/v1")))
                .isInstanceOf(IllegalStateException.class);
    }
}
