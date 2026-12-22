package com.interwallets.audit.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ResourceRefsTests {

    @Test
    void accountKeepsOnlyLastFourCharacters() {
        assertThat(ResourceRefs.mask("account:A-0001")).isEqualTo("account:****0001");
    }

    @Test
    void shortAccountIsHiddenCompletely() {
        assertThat(ResourceRefs.mask("account:0001")).isEqualTo("account:****");
        assertThat(ResourceRefs.mask("account:")).isEqualTo("account:****");
    }

    @Test
    void internalReferencesAreKept() {
        String transfer = "transfer:3f1c9a52-7d1e-4b8a-9c3e-2a5b6c7d8e9f";
        assertThat(ResourceRefs.mask(transfer)).isEqualTo(transfer);
        assertThat(ResourceRefs.mask("consent:42")).isEqualTo("consent:42");
        assertThat(ResourceRefs.mask("link:42")).isEqualTo("link:42");
    }

    @Test
    void unknownOrMissingPrefixIsMasked() {
        assertThat(ResourceRefs.mask("A-0001")).isEqualTo("****0001");
        assertThat(ResourceRefs.mask("iban:AR1234567890")).isEqualTo("****7890");
        assertThat(ResourceRefs.mask("abc")).isEqualTo("****");
    }

    @Test
    void nullStaysNull() {
        assertThat(ResourceRefs.mask(null)).isNull();
    }
}
