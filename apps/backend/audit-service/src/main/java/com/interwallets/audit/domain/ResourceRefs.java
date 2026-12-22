package com.interwallets.audit.domain;

import java.util.Set;

/**
 * Masks the {@code resource_ref} of an audit event before it is stored (RNF-41, T-05).
 *
 * <p>References use the {@code type:value} format. Internal identifiers ({@code transfer:},
 * {@code consent:}, {@code link:}) are kept as they are. Account identifiers keep only their last
 * four characters, like {@code maskedRef} in consent-service, but the full value is never shown:
 * a value of four characters or fewer is hidden completely. A reference without a known prefix is
 * masked too.</p>
 */
public final class ResourceRefs {

    private static final int VISIBLE = 4;
    private static final String HIDDEN = "****";
    private static final Set<String> INTERNAL = Set.of("transfer", "consent", "link");

    private ResourceRefs() {
    }

    public static String mask(String ref) {
        if (ref == null) {
            return null;
        }
        int colon = ref.indexOf(':');
        if (colon > 0) {
            String type = ref.substring(0, colon);
            String value = ref.substring(colon + 1);
            if (INTERNAL.contains(type)) {
                return ref;
            }
            if (type.equals("account")) {
                return type + ":" + tail(value);
            }
        }
        return tail(ref);
    }

    private static String tail(String value) {
        return value.length() <= VISIBLE ? HIDDEN : HIDDEN + value.substring(value.length() - VISIBLE);
    }
}
