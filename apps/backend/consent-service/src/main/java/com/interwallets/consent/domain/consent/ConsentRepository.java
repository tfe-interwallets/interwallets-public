package com.interwallets.consent.domain.consent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsentRepository extends JpaRepository<Consent, UUID> {

    List<Consent> findByLinkId(UUID linkId);

    /** The current consent of a link: the most recent one that is not revoked. */
    Optional<Consent> findFirstByLinkIdAndRevokedAtIsNullOrderByGrantedAtDesc(UUID linkId);

    /** The most recent consent, revoked or not (to show the scope of a revoked link). */
    Optional<Consent> findFirstByLinkIdOrderByGrantedAtDesc(UUID linkId);
}
