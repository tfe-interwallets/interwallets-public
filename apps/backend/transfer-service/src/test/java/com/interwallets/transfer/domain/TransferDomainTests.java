package com.interwallets.transfer.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferDomainTests {

    @Test
    void scopesTheSameIdempotencyKeyToItsOwner() {
        var key = new IdempotencyKey("owner", "request");
        var copy = new IdempotencyKey("owner", "request");

        assertThat(key).isEqualTo(copy).hasSameHashCodeAs(copy);
        assertThat(key).isNotEqualTo(new IdempotencyKey("other", "request"))
                .isNotEqualTo(new IdempotencyKey("owner", "another"));
    }

    @Test
    void anAttemptCanOnlyBeDispatchedOnceAndAReceiptCannotBeOverwritten() {
        var leg = TransferLeg.pending(UUID.randomUUID(), LegType.CREDIT);
        var receipt = ProviderResult.confirmed("credit-receipt");

        assertThatIllegalStateException().isThrownBy(() -> leg.record(receipt));
        leg.beginAttempt();
        assertThatIllegalStateException().isThrownBy(leg::beginAttempt);
        leg.record(receipt);
        assertThatIllegalStateException().isThrownBy(() -> leg.record(ProviderResult.unknown()));

        assertThat(leg.getProviderRef()).isEqualTo("credit-receipt");
        assertThat(leg.getAttempts()).isOne();
    }

    @Test
    void rejectsContradictoryProviderEvidence() {
        assertThatIllegalArgumentException().isThrownBy(() -> ProviderResult.confirmed(" "));
        assertThatIllegalArgumentException().isThrownBy(() -> ProviderResult.rejected("timeout"));
        assertThatIllegalArgumentException().isThrownBy(() -> new ProviderResult(LegStatus.UNKNOWN, "receipt", null));
        assertThatIllegalArgumentException().isThrownBy(() -> new ProviderResult(LegStatus.PENDING, null, null));
    }
}
