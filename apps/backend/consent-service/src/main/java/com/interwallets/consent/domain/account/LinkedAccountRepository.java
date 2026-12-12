package com.interwallets.consent.domain.account;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LinkedAccountRepository extends JpaRepository<LinkedAccount, UUID> {

    List<LinkedAccount> findByLinkId(UUID linkId);

    List<LinkedAccount> findByLinkIdIn(Collection<UUID> linkIds);

    Optional<LinkedAccount> findByLinkIdAndExternalAccountId(UUID linkId, String externalAccountId);
}
