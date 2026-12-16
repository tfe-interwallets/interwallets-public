package com.interwallets.transfer.infrastructure.config;

import com.interwallets.transfer.application.PersistentTransferOperations;
import com.interwallets.transfer.application.TransferExecutionService;
import com.interwallets.transfer.application.TransferIntentService;
import com.interwallets.transfer.application.TransferStatusReader;
import com.interwallets.transfer.infrastructure.recovery.VerificationJob;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** Opt in only with real adapters or dedicated test doubles. Never mix with the demo store. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.transfer.mock-enabled", havingValue = "false")
@ConditionalOnProperty(name = "app.transfer.verification.enabled", havingValue = "true")
@Import({PersistentTransferOperations.class, TransferIntentService.class,
        TransferExecutionService.class, TransferStatusReader.class, VerificationJob.class})
class RecoveryConfiguration {
}
