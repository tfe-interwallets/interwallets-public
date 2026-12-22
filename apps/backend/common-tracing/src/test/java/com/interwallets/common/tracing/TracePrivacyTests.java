package com.interwallets.common.tracing;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import org.junit.jupiter.api.Test;

class TracePrivacyTests {
    @Test
    void removesRawUrlsButKeepsTemplatesAndStatus() {
        Observation.Context context = new Observation.Context();
        String[] keys = {"http.url", "http.target", "url.full", "url.path", "url.query"};
        for (String key : keys) {
            context.addHighCardinalityKeyValue(KeyValue.of(key, "/accounts/A-0001"));
            context.addLowCardinalityKeyValue(KeyValue.of(key, "/accounts/A-0001"));
        }
        context.addLowCardinalityKeyValue(KeyValue.of("http.route", "/accounts/{id}"));
        context.addLowCardinalityKeyValue(KeyValue.of("status", "200"));
        var filtered = new TracePrivacyAutoConfiguration().removeRawHttpUrls().map(context);
        assertThat(filtered.getAllKeyValues()).extracting(KeyValue::getValue)
                .containsExactlyInAnyOrder("/accounts/{id}", "200");
    }
}
