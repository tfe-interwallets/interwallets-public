package com.interwallets.transfer.infrastructure.recovery;

import com.interwallets.transfer.application.TransferExecutionService;
import com.interwallets.transfer.application.VerificationPolicy;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;

public class VerificationJob {

    private static final Logger log = LoggerFactory.getLogger(VerificationJob.class);

    private final TransferOrderRepository orders;
    private final TransferExecutionService service;
    private final VerificationPolicy policy;
    private final Clock clock;

    public VerificationJob(
            TransferOrderRepository orders,
            TransferExecutionService service,
            VerificationPolicy policy,
            Clock clock) {
        this.orders = orders;
        this.service = service;
        this.policy = policy;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.transfer.verification.poll-interval:5s}",
            initialDelayString = "${app.transfer.verification.poll-interval:5s}")
    public void runDueChecks() {
        var batch = PageRequest.of(0, policy.batchSize());
        for (UUID id : orders.dueAt(clock.instant(), batch)) {
            try {
                service.recover(id);
            } catch (RuntimeException ex) {
                // The lease expires without losing the original operation reference.
                log.warn("Transfer verification deferred for order {} ({})", id, ex.getClass().getSimpleName());
            }
        }
    }
}
