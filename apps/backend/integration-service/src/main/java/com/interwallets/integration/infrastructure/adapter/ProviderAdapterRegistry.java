package com.interwallets.integration.infrastructure.adapter;

import com.interwallets.integration.domain.port.ProviderAdapter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Resolves the adapter for a provider code. */
@Component
public class ProviderAdapterRegistry {

    private final Map<String, ProviderAdapter> adapters;

    public ProviderAdapterRegistry(List<ProviderAdapter> adapters) {
        this.adapters = adapters.stream()
                .collect(Collectors.toUnmodifiableMap(ProviderAdapter::providerCode, Function.identity()));
    }

    public ProviderAdapter get(String providerCode) {
        ProviderAdapter adapter = adapters.get(providerCode);
        if (adapter == null) {
            throw new IllegalArgumentException("Unknown provider: " + providerCode);
        }
        return adapter;
    }

    /** The adapter of a provider code, empty when the code is unknown. */
    public Optional<ProviderAdapter> find(String providerCode) {
        return Optional.ofNullable(adapters.get(providerCode));
    }

    public Set<String> providerCodes() {
        return adapters.keySet();
    }
}
