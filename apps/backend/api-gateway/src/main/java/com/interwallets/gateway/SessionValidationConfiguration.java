package com.interwallets.gateway;

import com.interwallets.common.security.CommonSecurityProperties;
import com.interwallets.common.security.JwtValidation;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierReactiveJwtDecoder;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Configuration(proxyBeanMethods = false)
class SessionValidationConfiguration {
    private static final ParameterizedTypeReference<Map<String, Object>> CLAIMS =
            new ParameterizedTypeReference<>() {};

    @Bean
    ReactiveJwtDecoder sessionAwareDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer,
            CommonSecurityProperties properties) {
        ReactiveJwtDecoder local = new SupplierReactiveJwtDecoder(() -> {
            var decoder = NimbusReactiveJwtDecoder.withIssuerLocation(issuer).build();
            decoder.setJwtValidator(JwtValidation.validator(issuer, properties.audience()));
            return decoder;
        });
        return withSessionCheck(local, WebClient.create(), issuer + "/protocol/openid-connect/userinfo");
    }

    // Only forward locally validated tokens to the configured issuer. Never cache a positive decision.
    static ReactiveJwtDecoder withSessionCheck(ReactiveJwtDecoder local, WebClient client, String endpoint) {
        return token -> local.decode(token).flatMap(jwt -> client.get().uri(endpoint)
                .headers(headers -> headers.setBearerAuth(jwt.getTokenValue()))
                .retrieve()
                .bodyToMono(CLAIMS)
                .timeout(Duration.ofSeconds(2))
                .filter(current -> matches(jwt, current))
                .switchIfEmpty(Mono.error(new BadJwtException("Inactive session or changed roles")))
                .onErrorMap(error -> !(error instanceof BadJwtException),
                        error -> new BadJwtException("Session could not be verified"))
                .thenReturn(jwt));
    }

    private static boolean matches(Jwt jwt, Map<String, Object> current) {
        if (jwt.getSubject() == null || !jwt.getSubject().equals(current.get("sub"))
                || !(jwt.getClaim("realm_access") instanceof Map<?, ?> previous)
                || !(previous.get("roles") instanceof List<?> issued) || issued.isEmpty()
                || !(current.get("realm_access") instanceof Map<?, ?> access)
                || !(access.get("roles") instanceof List<?> active)) {
            return false;
        }
        return active.containsAll(issued);
    }
}
