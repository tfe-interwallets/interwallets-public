package com.interwallets.consent.domain.link;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

/** Every query filters by {@code userSub}: a user never reaches another user's links (RF-03). */
public interface ProviderLinkRepository extends JpaRepository<ProviderLink, UUID> {

    List<ProviderLink> findByUserSubOrderByLinkedAtDesc(String userSub);

    List<ProviderLink> findByUserSubAndStatus(String userSub, ProviderLinkStatus status);

    /** The current link (LINKED or EXPIRED). The partial unique index guarantees at most one. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ProviderLink> findFirstByUserSubAndProviderCodeAndStatusNot(
            String userSub, String providerCode, ProviderLinkStatus status);

    /** The most recent link, including revoked history. */
    Optional<ProviderLink> findFirstByUserSubAndProviderCodeOrderByLinkedAtDesc(String userSub, String providerCode);
}
