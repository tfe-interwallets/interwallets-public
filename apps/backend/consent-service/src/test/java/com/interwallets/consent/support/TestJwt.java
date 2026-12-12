package com.interwallets.consent.support;

import com.interwallets.consent.infrastructure.security.SecurityConfig;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Test tokens signed with a local RSA key, shaped like the ones of the Keycloak realm {@code interwallets}. */
public final class TestJwt {

    public static final String ISSUER = "http://localhost:8180/realms/interwallets";
    public static final String AUDIENCE = "interwallets-api";
    public static final String ALL_SCOPES = "accounts:read transfers:write";

    private static final KeyPair KEY_PAIR = generateKeyPair();
    private static final JwtEncoder ENCODER = encoder();

    private TestJwt() {
    }

    /** A {@code wallet-user} with every scope. */
    public static String user(String sub) {
        return token(sub, ALL_SCOPES, "wallet-user");
    }

    public static String token(String sub, String scopes, String... roles) {
        return encode(ENCODER, claims(sub, scopes, roles).build());
    }

    /** A {@code wallet-user} token whose claims are changed by {@code change} (expiry, audience, issuer…). */
    public static String userWith(String sub, Consumer<JwtClaimsSet.Builder> change) {
        JwtClaimsSet.Builder builder = claims(sub, ALL_SCOPES, "wallet-user");
        change.accept(builder);
        return encode(ENCODER, builder.build());
    }

    /** A valid-looking {@code wallet-user} token signed with a key the service does not trust. */
    public static String userSignedWithForeignKey(String sub) {
        return encode(encoder(generateKeyPair()), claims(sub, ALL_SCOPES, "wallet-user").build());
    }

    /**
     * Decoder that trusts the local key; replaces the lazy Keycloak decoder of {@code SecurityConfig}. It applies
     * the same validator as production ({@link SecurityConfig#tokenValidator}): expiry, issuer and audience.
     */
    public static JwtDecoder decoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEY_PAIR.getPublic()).build();
        decoder.setJwtValidator(SecurityConfig.tokenValidator(ISSUER, AUDIENCE));
        return decoder;
    }

    private static JwtClaimsSet.Builder claims(String sub, String scopes, String... roles) {
        Instant now = Instant.now();
        return JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(sub)
                .audience(List.of(AUDIENCE))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("scope", scopes)
                .claim("realm_access", Map.of("roles", List.of(roles)));
    }

    private static String encode(JwtEncoder encoder, JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId("test").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static JwtEncoder encoder() {
        return encoder(KEY_PAIR);
    }

    private static JwtEncoder encoder(KeyPair keyPair) {
        RSAKey rsaKey = new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                .privateKey((RSAPrivateKey) keyPair.getPrivate())
                .keyID("test")
                .build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(rsaKey)));
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
