package com.interwallets.consent.domain.error;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.interwallets.consent.domain.error.ConsentErrorCode.Kind;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * The slugs are part of the API contract ({@code type} and {@code title} of every error answer) and come from the
 * constant names. This pins them: renaming a constant has to fail here, not silently change what clients see.
 */
class ConsentErrorCodeTests {

    @Test
    void slugsAndKindsAreTheContract() {
        Map<String, Kind> expected = new LinkedHashMap<>();
        expected.put("provider_not_found", Kind.NOT_FOUND);
        expected.put("link_not_found", Kind.NOT_FOUND);
        expected.put("link_transition_not_allowed", Kind.CONFLICT);
        expected.put("concurrent_modification", Kind.CONFLICT);
        expected.put("invalid_scope", Kind.INVALID_INPUT);

        Map<String, Kind> actual = Arrays.stream(ConsentErrorCode.values())
                .collect(Collectors.toMap(
                        ConsentErrorCode::slug, ConsentErrorCode::kind, (a, b) -> a, LinkedHashMap::new));

        assertEquals(expected, actual);
    }
}
