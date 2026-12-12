package com.interwallets.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class KeycloakAuthoritiesTests {

    private final KeycloakAuthorities authorities = new KeycloakAuthorities();

    @Test
    void splitsTheSpaceSeparatedScopeStringThatKeycloakSends() {
        Jwt jwt = jwt(claims -> claims.put("scope", " openid  accounts:read transfers:write "));

        assertThat(names(jwt)).containsExactly("SCOPE_openid", "SCOPE_accounts:read", "SCOPE_transfers:write");
    }

    @Test
    void acceptsAScopeList() {
        Jwt jwt = jwt(claims -> claims.put("scope", List.of("accounts:read", "transfers:write")));

        assertThat(names(jwt)).containsExactly("SCOPE_accounts:read", "SCOPE_transfers:write");
    }

    @Test
    void mapsRealmRolesToRoleAuthorities() {
        Jwt jwt = jwt(claims -> claims.put("realm_access", Map.of("roles", List.of("wallet-user", "platform-admin"))));

        assertThat(names(jwt)).containsExactly("ROLE_wallet-user", "ROLE_platform-admin");
    }

    @Test
    void grantsNothingWithoutScopeOrRoles() {
        assertThat(names(jwt(claims -> { }))).isEmpty();
    }

    @Test
    void keepsSubAsThePrincipalName() {
        Jwt jwt = jwt(claims -> claims.put("scope", "accounts:read"));

        assertThat(KeycloakAuthorities.jwtAuthenticationConverter().convert(jwt).getName()).isEqualTo("user-1");
    }

    private List<String> names(Jwt jwt) {
        return authorities.convert(jwt).stream().map(GrantedAuthority::getAuthority).toList();
    }

    static Jwt jwt(Consumer<Map<String, Object>> claims) {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("user-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claims(claims)
                .build();
    }
}
