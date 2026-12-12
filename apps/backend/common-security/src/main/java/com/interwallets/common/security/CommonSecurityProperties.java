package com.interwallets.common.security;

import java.util.List;
import java.util.stream.Stream;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.security.*}.
 *
 * @param audience    the {@code aud} every token must carry (required)
 * @param publicPaths paths open without a token, besides the actuator health and info endpoints
 * @param deniedPaths paths refused to everyone, even with a valid token
 */
@ConfigurationProperties("app.security")
public record CommonSecurityProperties(String audience, List<String> publicPaths, List<String> deniedPaths) {

    /** Always public: liveness/readiness probes and build info. */
    static final List<String> ACTUATOR_PUBLIC_PATHS = List.of("/actuator/health", "/actuator/health/**", "/actuator/info");

    public CommonSecurityProperties {
        if (audience == null || audience.isBlank()) {
            throw new IllegalStateException("app.security.audience is required");
        }
        publicPaths = publicPaths == null ? List.of() : List.copyOf(publicPaths);
        deniedPaths = deniedPaths == null ? List.of() : List.copyOf(deniedPaths);
    }

    String[] allPublicPaths() {
        return Stream.concat(ACTUATOR_PUBLIC_PATHS.stream(), publicPaths.stream())
                .toArray(String[]::new);
    }
}
