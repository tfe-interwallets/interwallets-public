package com.interwallets.transfer.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.TransferStatus;
import java.util.Arrays;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Local smoke measurements only. No wall-clock thresholds or simulated network latency. */
final class TransferPilot {

    private static final Logger log = LoggerFactory.getLogger(TransferPilot.class);
    private static final int SAMPLES = 20;

    enum Scenario {
        SUCCESS, INSUFFICIENT_FUNDS, COMPENSATION, CREDIT_RECOVERY
    }

    private TransferPilot() {
    }

    static void measure(Scenario scenario, WalletSimulator wallet, TransferExecutionService service) {
        long[] samples = new long[SAMPLES];
        run(scenario, wallet, service);
        for (int i = 0; i < samples.length; i++) {
            samples[i] = run(scenario, wallet, service);
        }
        Arrays.sort(samples);
        long median = (samples[SAMPLES / 2 - 1] + samples[SAMPLES / 2]) / 2;
        long p95 = samples[(int) Math.ceil(0.95 * SAMPLES) - 1];
        log.info("Transfer pilot {} samples={} medianUs={} p95Us={}", scenario, SAMPLES, median / 1000, p95 / 1000);
    }

    private static long run(Scenario scenario, WalletSimulator wallet, TransferExecutionService service) {
        wallet.reset();
        if (scenario == Scenario.COMPENSATION) {
            wallet.fail(LegType.CREDIT, WalletSimulator.Failure.REJECT);
        }
        if (scenario == Scenario.CREDIT_RECOVERY) {
            wallet.fail(LegType.CREDIT, WalletSimulator.Failure.TIMEOUT_AFTER);
        }
        long cents = scenario == Scenario.INSUFFICIENT_FUNDS ? 48001 : 10000;
        var command = new RegisterTransfer(wallet.owner, UUID.randomUUID(), wallet.source, wallet.destination,
                cents, "USD", UUID.randomUUID());

        long start = System.nanoTime();
        var order = service.execute(command);
        if (scenario == Scenario.CREDIT_RECOVERY) {
            assertThat(order.getStatus()).isEqualTo(TransferStatus.PENDING_VERIFICATION);
            start = System.nanoTime();
            order = service.check(wallet.owner, order.getId()).orElseThrow();
        }
        long elapsed = System.nanoTime() - start;

        TransferStatus expected = switch (scenario) {
            case SUCCESS, CREDIT_RECOVERY -> TransferStatus.COMPLETED;
            case INSUFFICIENT_FUNDS, COMPENSATION -> TransferStatus.REJECTED;
        };
        assertThat(order.getStatus()).isEqualTo(expected);
        assertThat(wallet.calls(LegType.DEBIT)).isOne();
        assertThat(wallet.calls(LegType.CREDIT)).isEqualTo(scenario == Scenario.INSUFFICIENT_FUNDS ? 0 : 1);
        assertThat(wallet.calls(LegType.COMPENSATION)).isEqualTo(scenario == Scenario.COMPENSATION ? 1 : 0);
        assertThat(wallet.lookups()).isEqualTo(scenario == Scenario.CREDIT_RECOVERY ? 1 : 0);
        assertThat(wallet.balance(wallet.source).add(wallet.balance(wallet.destination)))
                .isEqualByComparingTo("10356.54");
        return elapsed;
    }
}
