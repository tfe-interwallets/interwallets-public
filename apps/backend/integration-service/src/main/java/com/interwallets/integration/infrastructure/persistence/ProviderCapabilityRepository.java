package com.interwallets.integration.infrastructure.persistence;

import com.interwallets.integration.domain.ProviderCapability;
import com.interwallets.integration.domain.ProviderCapabilityId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderCapabilityRepository
        extends JpaRepository<ProviderCapability, ProviderCapabilityId> {

    List<ProviderCapability> findByIdProviderCode(String providerCode);
}
