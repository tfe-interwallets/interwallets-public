package com.interwallets.common.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

/** Maps a Keycloak token to authorities: {@code scope} to {@code SCOPE_*}, realm roles to {@code ROLE_*}. */
public final class KeycloakAuthorities implements Converter<Jwt, Collection<GrantedAuthority>> {

    /** A converter whose authorities come from {@link KeycloakAuthorities}; the principal name stays {@code sub}. */
    public static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakAuthorities());
        return converter;
    }

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        List<GrantedAuthority> authorities = new ArrayList<>();

        // Keycloak sends "scope" as ONE space-separated string (RFC 6749 §3.3), e.g.
        // "openid profile accounts:read transfers:write". getClaimAsStringList would keep it as a single
        // element and no SCOPE_ authority would ever match, so split it. A list claim is also accepted.
        Object scopeClaim = jwt.getClaim("scope");
        Collection<?> scopes = scopeClaim instanceof String value
                ? List.of(value.trim().split("\\s+"))
                : scopeClaim instanceof Collection<?> values ? values : List.of();
        scopes.stream()
                .map(String::valueOf)
                .filter(scope -> !scope.isBlank())
                .forEach(scope -> authorities.add(new SimpleGrantedAuthority("SCOPE_" + scope)));

        Map<String, Object> realmAccess = jwt.getClaim("realm_access");
        if (realmAccess != null && realmAccess.get("roles") instanceof Collection<?> roles) {
            roles.forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role)));
        }
        return authorities;
    }
}
