package com.interwallets.transfer.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RegisterTransferTests {

    private final UUID source = UUID.randomUUID();
    private final UUID destination = UUID.randomUUID();

    @Test
    void fingerprintsOnlyTheNormalizedTransferDetails() {
        String hash = command(source, destination, 100, "USD").requestHash();

        assertThat(command(source, destination, 100, "USD").requestHash()).isEqualTo(hash);
        assertThat(command(destination, source, 100, "USD").requestHash()).isNotEqualTo(hash);
        assertThat(command(source, destination, 101, "USD").requestHash()).isNotEqualTo(hash);
        assertThat(command(source, destination, 100, "ARS").requestHash()).isNotEqualTo(hash);
    }

    @Test
    void convertsCentsExactlyAtBothLimits() {
        assertThat(command(source, destination, 1, "USD").amount()).isEqualByComparingTo("0.01");
        assertThat(command(source, destination, 99_999_999_999_999_999L, "USD").amount())
                .isEqualByComparingTo("999999999999999.99");
    }

    @ParameterizedTest
    @ValueSource(longs = {-1, 0, 100_000_000_000_000_000L})
    void rejectsAmountsOutsideTheDatabaseRange(long cents) {
        assertThatIllegalArgumentException().isThrownBy(() -> command(source, destination, cents, "USD"));
    }

    @Test
    void rejectsInvalidIdentityAccountPairAndCurrency() {
        assertThatIllegalArgumentException().isThrownBy(() -> new RegisterTransfer(
                " ", UUID.randomUUID(), source, destination, 100, "USD", UUID.randomUUID()));
        assertThatIllegalArgumentException().isThrownBy(() -> command(source, source, 100, "USD"));
        assertThatIllegalArgumentException().isThrownBy(() -> command(source, destination, 100, "US"));
    }

    private RegisterTransfer command(UUID from, UUID to, long cents, String currency) {
        return new RegisterTransfer("wallet-user", UUID.randomUUID(), from, to, cents, currency, UUID.randomUUID());
    }
}
