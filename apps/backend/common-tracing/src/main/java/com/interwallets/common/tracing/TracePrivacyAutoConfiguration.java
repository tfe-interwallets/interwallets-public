package com.interwallets.common.tracing;

import io.micrometer.observation.ObservationFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class TracePrivacyAutoConfiguration {
    // Raw client and server URLs may contain provider account IDs. Keep route templates and status.
    private static final String[] RAW_URLS = {"http.url", "http.target", "url.full", "url.path", "url.query"};

    @Bean
    ObservationFilter removeRawHttpUrls() {
        return context -> context.removeHighCardinalityKeyValues(RAW_URLS).removeLowCardinalityKeyValues(RAW_URLS);
    }
}
