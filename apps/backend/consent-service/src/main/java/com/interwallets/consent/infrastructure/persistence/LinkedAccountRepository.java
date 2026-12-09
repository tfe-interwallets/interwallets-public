package com.interwallets.consent.infrastructure.persistence;

import com.interwallets.consent.domain.LinkedAccount;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LinkedAccountRepository extends JpaRepository<LinkedAccount, UUID> {

    List<LinkedAccount> findByLinkId(UUID linkId);

    Optional<LinkedAccount> findByLinkIdAndExternalAccountId(UUID linkId, String externalAccountId);
}
