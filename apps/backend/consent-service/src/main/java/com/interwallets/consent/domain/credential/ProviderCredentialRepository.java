package com.interwallets.consent.domain.credential;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderCredentialRepository extends JpaRepository<ProviderCredential, UUID> {

    Optional<ProviderCredential> findByLinkId(UUID linkId);
}
