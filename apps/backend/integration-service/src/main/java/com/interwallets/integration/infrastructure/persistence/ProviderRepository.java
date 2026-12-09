package com.interwallets.integration.infrastructure.persistence;

import com.interwallets.integration.domain.Provider;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderRepository extends JpaRepository<Provider, String> {
}
