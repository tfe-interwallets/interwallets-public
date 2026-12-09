package com.interwallets.consent.infrastructure.persistence;

import com.interwallets.consent.domain.Consent;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsentRepository extends JpaRepository<Consent, UUID> {

    List<Consent> findByLinkId(UUID linkId);
}
