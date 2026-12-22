package com.interwallets.consent.infrastructure.audit;

import com.interwallets.consent.application.port.out.ConsentAudit;
import com.interwallets.consent.domain.consent.ConsentScope;
import com.interwallets.consent.domain.link.ProviderLink;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Repository
public class ConsentAuditStore implements ConsentAudit {
    private static final Logger AUDIT = LoggerFactory.getLogger("interwallets.audit.consent");
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public ConsentAuditStore(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(ProviderLink link, String action, ConsentScope scope, String outcome) {
        String provider = link.getProviderCode();
        String subject = link.getUserSub();
        String permission = scope == null ? "-" : scope.name();
        String operation = String.join(".", "consent", action, provider, permission);
        jdbc.update("""
                INSERT INTO consent_audit_event (id, occurred_at, actor_sub, link_id, action, outcome)
                VALUES (?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), Timestamp.from(clock.instant()), subject, link.getId(), operation, outcome);

        // Only the database row is authoritative. Never log success on a rolled-back transaction.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                AUDIT.info("consent_audit action={} sub={} provider={} scope={} outcome={}",
                        action, subject.matches("[0-9a-fA-F-]{36}") ? subject : "opaque", provider, permission, outcome);
            }
        });
    }
}
