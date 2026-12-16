package com.interwallets.transfer.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class VerificationPolicyTests {

    private static final Duration SECOND = Duration.ofSeconds(1);

    @Test
    void keepsCheckingAtTheCapEvenAfterManyFailures() {
        var policy = new VerificationPolicy(SECOND, SECOND.multipliedBy(3), SECOND, 1);
        assertThat(policy.delay(0)).isEqualTo(SECOND);
        assertThat(policy.delay(1)).isEqualTo(SECOND.multipliedBy(2));
        assertThat(policy.delay(Integer.MAX_VALUE)).isEqualTo(SECOND.multipliedBy(3));
    }

    @Test
    void rejectsInvalidDelaysLeasesAndBatchSizes() {
        assertThatIllegalArgumentException().isThrownBy(() -> new VerificationPolicy(Duration.ZERO, SECOND, SECOND, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new VerificationPolicy(SECOND, Duration.ZERO, SECOND, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new VerificationPolicy(SECOND, SECOND, Duration.ZERO, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new VerificationPolicy(SECOND, SECOND, SECOND, 0));
    }
}
