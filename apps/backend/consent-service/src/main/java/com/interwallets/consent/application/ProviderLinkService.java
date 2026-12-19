package com.interwallets.consent.application;

import com.interwallets.consent.application.exception.LinkNotFoundException;
import com.interwallets.consent.application.model.ActiveAccount;
import com.interwallets.consent.application.model.LinkResult;
import com.interwallets.consent.application.model.LinkState;
import com.interwallets.consent.application.model.ProviderInfo;
import com.interwallets.consent.application.model.ProviderState;
import com.interwallets.consent.application.port.out.ProviderAccountsPort;
import com.interwallets.consent.application.port.out.ProviderDirectory;
import com.interwallets.consent.domain.account.LinkedAccount;
import com.interwallets.consent.domain.account.LinkedAccountRepository;
import com.interwallets.consent.domain.consent.Consent;
import com.interwallets.consent.domain.consent.ConsentRepository;
import com.interwallets.consent.domain.consent.ConsentScope;
import com.interwallets.consent.domain.consent.InvalidScopeException;
import com.interwallets.consent.domain.link.InvalidLinkTransitionException;
import com.interwallets.consent.domain.link.ProviderLink;
import com.interwallets.consent.domain.link.ProviderLinkRepository;
import com.interwallets.consent.domain.link.ProviderLinkStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Links, consents and linked accounts of a user (RF-03..RF-07, RF-48, RF-49, T-18).
 *
 * <p>{@code userSub} always comes from the token, never from the request: every query filters by it, so a user
 * never reads or changes another user's links (RF-03, RNF-02).</p>
 *
 * <p>Transactions are explicit ({@link TransactionTemplate}) because {@link #link} retries in a NEW transaction
 * when a concurrent request wins the partial unique index: the failed one cannot be reused.</p>
 */
// Domain rules (A-05) live in the entities: Consent.authorizes(scope, now) and ProviderLink.expireIfLapsed(...).
// [PENDIENTE A-06/B-08] list()/state() still persist the lazy expiry on read; moving it out of the GET depends on
// the audit decision. Splitting this class into more services was tried and reverted (2026-12-11): it added classes
// without making it clearer. See docs/implementation/consent-ms-build1/consent-service-architecture-proposal.md (P3).
@Service
public class ProviderLinkService {

    private static final ProviderLinkStatus REVOKED = ProviderLinkStatus.REVOKED;

    /** Separate logger so the audit lines can be filtered or routed on their own. */
    private static final Logger AUDIT = LoggerFactory.getLogger("interwallets.audit.consent");

    private final ProviderLinkRepository links;
    private final ConsentRepository consents;
    private final LinkedAccountRepository linkedAccounts;
    private final ProviderDirectory directory;
    private final ProviderAccountsPort accountsPort;
    private final Clock clock;
    private final Duration ttl;
    private final TransactionTemplate tx;

    public ProviderLinkService(
            ProviderLinkRepository links,
            ConsentRepository consents,
            LinkedAccountRepository linkedAccounts,
            ProviderDirectory directory,
            ProviderAccountsPort accountsPort,
            Clock clock,
            ConsentProperties properties,
            PlatformTransactionManager transactionManager) {
        this.links = links;
        this.consents = consents;
        this.linkedAccounts = linkedAccounts;
        this.directory = directory;
        this.accountsPort = accountsPort;
        this.clock = clock;
        this.ttl = properties.ttl();
        this.tx = new TransactionTemplate(transactionManager);
    }

    /**
     * Every provider of the catalog with its status for the user (RF-07). A LINKED link whose consent ran out
     * becomes EXPIRED here (lazy expiry, T-18).
     */
    public List<ProviderState> list(String userSub) {
        return tx.execute(status -> {
            Instant now = now();
            Map<String, ProviderLink> latestByProvider = new HashMap<>();
            for (ProviderLink link : links.findByUserSubOrderByLinkedAtDesc(userSub)) {
                // The most recent link wins; on a tie, the current (not revoked) one.
                latestByProvider.merge(link.getProviderCode(), link, (kept, candidate) ->
                        kept.getStatus() == REVOKED && candidate.getStatus() != REVOKED ? candidate : kept);
            }
            List<UUID> linkIds = latestByProvider.values().stream().map(ProviderLink::getId).toList();
            Map<UUID, List<LinkedAccount>> accountsByLink = linkIds.isEmpty()
                    ? Map.of()
                    : linkedAccounts.findByLinkIdIn(linkIds).stream()
                            .collect(Collectors.groupingBy(LinkedAccount::getLinkId));

            return directory.all().stream()
                    .map(provider -> {
                        ProviderLink link = latestByProvider.get(provider.code());
                        return link == null
                                ? ProviderState.notLinked(provider)
                                : state(provider, link, accountsByLink.getOrDefault(link.getId(), List.of()), now);
                    })
                    .toList();
        });
    }

    /**
     * Links a provider with a consent of {@code scope} and associates its accounts (RF-04, RF-05, RF-49).
     *
     * <p>Idempotent: if the current consent is active and already covers {@code scope}, nothing changes. An
     * expired link, or an upgrade from READ to TRANSFER, gets a new consent. A revoked link is history: linking
     * again creates a new link.</p>
     *
     * <p>{@link LinkResult#created()} tells whether this call created the link, so the API can answer 201 or 200.</p>
     */
    public LinkResult link(String userSub, String providerCode, ConsentScope scope) {
        ProviderInfo provider = directory.require(providerCode);
        if (scope == ConsentScope.TRANSFER && !provider.supportsTransfers()) {
            throw new InvalidScopeException(scope.name());
        }
        try {
            return tx.execute(status -> doLink(userSub, provider, scope));
        } catch (DataIntegrityViolationException race) {
            // A concurrent request created the current link first: answer that one.
            ProviderState existing = tx.execute(status -> currentLink(userSub, providerCode)
                    .map(link -> state(provider, link, now()))
                    .orElseThrow(() -> race));
            // [AUDITORIA-PENDIENTE] RNF-08/T-06: vinculación concurrente resuelta con el vínculo existente.
            audit("link", userSub, providerCode, scope, "concurrent_existing");
            return new LinkResult(existing, false);
        }
    }

    /** Revokes the link and its consents (RF-06). Idempotent when it is already revoked. */
    public ProviderState revoke(String userSub, String providerCode) {
        ProviderInfo provider = directory.require(providerCode);
        return tx.execute(status -> {
            Instant now = now();
            Optional<ProviderLink> current = currentLink(userSub, providerCode);
            if (current.isPresent()) {
                ProviderLink link = current.get();
                consents.findByLinkId(link.getId()).forEach(consent -> consent.revoke(now));
                link.revoke(now);
                // [AUDITORIA-PENDIENTE] RNF-08/T-06: revocación de vínculo y consentimientos (RF-06).
                audit("revoke", userSub, providerCode, null, "revoked");
                return state(provider, link, now);
            }
            ProviderState alreadyRevoked = links
                    .findFirstByUserSubAndProviderCodeOrderByLinkedAtDesc(userSub, providerCode)
                    .map(link -> state(provider, link, now))
                    .orElseThrow(() -> new LinkNotFoundException(providerCode));
            // [AUDITORIA-PENDIENTE] RNF-08/T-06: revocación repetida (idempotente, sin cambios).
            audit("revoke", userSub, providerCode, null, "already_revoked");
            return alreadyRevoked;
        });
    }

    /**
     * Grants a new consent with the same scope, without unlinking (RF-48). Applies to an EXPIRED link and to a
     * LINKED one (it extends the expiry). A revoked link cannot be renewed: it has to be linked again.
     */
    public ProviderState renew(String userSub, String providerCode) {
        ProviderInfo provider = directory.require(providerCode);
        return tx.execute(status -> {
            Instant now = now();
            ProviderLink link = currentLink(userSub, providerCode).orElseThrow(() ->
                    links.findFirstByUserSubAndProviderCodeOrderByLinkedAtDesc(userSub, providerCode).isPresent()
                            ? new InvalidLinkTransitionException(REVOKED, "renew")
                            : new LinkNotFoundException(providerCode));
            ConsentScope scope = consents.findFirstByLinkIdOrderByGrantedAtDesc(link.getId())
                    .map(Consent::getScopes)
                    .orElse(ConsentScope.READ);
            replaceConsent(link, provider.supportsTransfers() ? scope : ConsentScope.READ, now);
            syncAccounts(link);
            // [AUDITORIA-PENDIENTE] RNF-08/T-06: renovación del consentimiento (RF-48).
            audit("renew", userSub, providerCode, scope, "renewed");
            return state(provider, link, now);
        });
    }

    /**
     * Accounts whose link has an active consent covering {@code scope} (RF-05). Used by query-service (READ) and
     * transfer-service (TRANSFER) through {@code /internal/consent/accounts}.
     *
     * <p>Links of a provider that is no longer in the catalog are left out: their accounts cannot be read
     * anyway.</p>
     */
    public List<ActiveAccount> activeAccounts(String userSub, ConsentScope scope) {
        Map<String, ProviderInfo> catalog = directory.all().stream()
                .collect(Collectors.toMap(ProviderInfo::code, provider -> provider));
        return tx.execute(status -> {
            Instant now = now();
            List<ActiveAccount> result = new ArrayList<>();
            for (ProviderLink link : links.findByUserSubAndStatus(userSub, ProviderLinkStatus.LINKED)) {
                ProviderInfo provider = catalog.get(link.getProviderCode());
                boolean covered = provider != null
                        && (scope != ConsentScope.TRANSFER || provider.supportsTransfers())
                        && currentConsent(link)
                        .filter(consent -> consent.authorizes(scope, now))
                        .isPresent();
                if (covered) {
                    owned(link, linkedAccounts.findByLinkId(link.getId())).forEach(account -> result.add(new ActiveAccount(
                            account.getId(),
                            account.getExternalAccountId(),
                            provider.code(),
                            provider.name(),
                            account.getCurrency(),
                            account.getMaskedRef())));
                }
            }
            return result;
        });
    }

    /** Recover an existing order across a relink without reviving the old consent. */
    public Optional<ActiveAccount> transferAccount(String subject, UUID originalId) {
        return tx.execute(status -> linkedAccounts.findById(originalId).flatMap(original ->
                links.findById(original.getLinkId())
                        .filter(link -> link.getUserSub().equals(subject))
                        .flatMap(link -> activeAccounts(subject, ConsentScope.TRANSFER).stream()
                                .filter(active -> active.providerCode().equals(link.getProviderCode()))
                                .filter(active -> active.externalAccountId().equals(original.getExternalAccountId()))
                                .filter(active -> active.currency().equals(original.getCurrency()))
                                .findFirst())));
    }

    private LinkResult doLink(String userSub, ProviderInfo provider, ConsentScope scope) {
        Instant now = now();
        Optional<ProviderLink> current = currentLink(userSub, provider.code());
        if (current.isPresent()) {
            ProviderLink link = current.get();
            boolean coveredAndActive = link.getStatus() == ProviderLinkStatus.LINKED
                    && currentConsent(link)
                            .filter(consent -> consent.authorizes(scope, now))
                            .isPresent();
            if (!coveredAndActive) {
                replaceConsent(link, scope, now);
            }
            syncAccounts(link);
            // [AUDITORIA-PENDIENTE] RNF-08/T-06: nuevo consentimiento sobre un vínculo existente (vencido o
            // cambio de alcance) o vinculación repetida sin cambios.
            audit("link", userSub, provider.code(), scope, coveredAndActive ? "unchanged" : "consent_replaced");
            return new LinkResult(state(provider, link, now), false);
        }

        // saveAndFlush: a concurrent link fails HERE, on the partial unique index, and link() retries.
        ProviderLink link = links.saveAndFlush(ProviderLink.create(userSub, provider.code(), now));
        consents.save(Consent.grant(link.getId(), scope, now, ttl));
        accountsPort.accountsFor(provider.code(), userSub)
                .forEach(account -> linkedAccounts.save(LinkedAccount.of(link.getId(), account)));
        // [AUDITORIA-PENDIENTE] RNF-08/T-06: vinculación nueva con su consentimiento (RF-04, RF-05).
        audit("link", userSub, provider.code(), scope, "created");
        return new LinkResult(state(provider, link, now), true);
    }

    private void syncAccounts(ProviderLink link) {
        var existing = linkedAccounts.findByLinkId(link.getId()).stream()
                .map(LinkedAccount::getExternalAccountId).collect(Collectors.toSet());
        accountsPort.accountsFor(link.getProviderCode(), link.getUserSub()).stream()
                .filter(account -> existing.add(account.externalAccountId()))
                .forEach(account -> linkedAccounts.save(LinkedAccount.of(link.getId(), account)));
    }

    // Hide old demo associations when switching to isolated subjects.
    private List<LinkedAccount> owned(ProviderLink link, List<LinkedAccount> candidates) {
        var allowed = accountsPort.accountsFor(link.getProviderCode(), link.getUserSub());
        return candidates.stream().filter(account -> allowed.stream().anyMatch(current ->
                current.externalAccountId().equals(account.getExternalAccountId())
                        && current.currency().equals(account.getCurrency()))).toList();
    }

    /** The previous consent is superseded (revoked) and a new one starts now. */
    private void replaceConsent(ProviderLink link, ConsentScope scope, Instant now) {
        currentConsent(link).ifPresent(consent -> consent.revoke(now));
        consents.save(Consent.grant(link.getId(), scope, now, ttl));
        link.reactivate(now);
    }

    private ProviderState state(ProviderInfo provider, ProviderLink link, Instant now) {
        return state(provider, link, linkedAccounts.findByLinkId(link.getId()), now);
    }

    private ProviderState state(ProviderInfo provider, ProviderLink link, List<LinkedAccount> accounts, Instant now) {
        Optional<Consent> current = currentConsent(link);
        boolean consentActive = current.filter(consent -> consent.isActiveAt(now)).isPresent();
        if (link.expireIfLapsed(consentActive, now)) {
            // [AUDITORIA-PENDIENTE] RNF-08/T-18: vencimiento detectado al consultar (no en el instante exacto).
            audit("expire", link.getUserSub(), provider.code(), null, "expired");
        }
        Consent shown = current.or(() -> consents.findFirstByLinkIdOrderByGrantedAtDesc(link.getId())).orElse(null);
        return new ProviderState(
                provider,
                LinkState.of(link.getStatus()),
                shown == null ? null : shown.getScopes(),
                shown == null || link.getStatus() == REVOKED ? null : shown.getExpiresAt(),
                owned(link, accounts));
    }

    private Optional<ProviderLink> currentLink(String userSub, String providerCode) {
        return links.findFirstByUserSubAndProviderCodeAndStatusNot(userSub, providerCode, REVOKED);
    }

    private Optional<Consent> currentConsent(ProviderLink link) {
        return consents.findFirstByLinkIdAndRevokedAtIsNullOrderByGrantedAtDesc(link.getId());
    }

    /**
     * [AUDITORIA-PENDIENTE] RNF-08, T-06: provisional audit record as a structured log line (who, provider,
     * action, scope, outcome; the correlation id comes from the log MDC). It is NOT immutable (RNF-42) and is
     * written before the transaction commits. Replace with an outbox event in the same transaction, consumed by
     * audit-service, when that service consumes events. Denied requests (403/404) are not recorded yet.
     */
    private static void audit(String action, String userSub, String providerCode, ConsentScope scope, String outcome) {
        AUDIT.info("consent_audit action={} sub={} provider={} scope={} outcome={}",
                action, userSub, providerCode, scope == null ? "-" : scope.name(), outcome);
    }

    /** Postgres keeps microseconds: truncating avoids comparing values that change after a round trip. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
