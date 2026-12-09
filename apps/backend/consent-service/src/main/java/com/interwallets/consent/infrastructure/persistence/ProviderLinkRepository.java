package com.interwallets.consent.infrastructure.persistence;

import com.interwallets.consent.domain.ProviderLink;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderLinkRepository extends JpaRepository<ProviderLink, UUID> {

    List<ProviderLink> findByUserId(UUID userId);
}
