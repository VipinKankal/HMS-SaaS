package com.hms.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtAccessTokenServiceTest {

    private KeyPair keyPair;
    private JwtAccessTokenService tokenService;
    private NimbusJwtDecoder decoder;
    private JwtEncoder encoder;

    @BeforeEach
    void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
        RSAKey signingKey = new RSAKey.Builder((java.security.interfaces.RSAPublicKey) keyPair.getPublic())
                .privateKey((java.security.interfaces.RSAPrivateKey) keyPair.getPrivate())
                .keyID(UUID.randomUUID().toString())
                .build();
        encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey)));
        tokenService = new JwtAccessTokenService(encoder, Clock.systemUTC());
        decoder = NimbusJwtDecoder.withPublicKey((java.security.interfaces.RSAPublicKey) keyPair.getPublic())
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
    }

    @Test
    void createsRs256TokenWithOnlySpecifiedIdentityAndTimeClaims() {
        String token = tokenService.createAccessToken(new JwtAccessTokenClaims(
                "user-123", "user-123", "org-456", "branch-789", List.of("DOCTOR"), 3));

        var decoded = decoder.decode(token);
        assertThat(decoded.getSubject()).isEqualTo("user-123");
        assertThat(decoded.getClaimAsString("userId")).isEqualTo("user-123");
        assertThat(decoded.getClaimAsString("organizationId")).isEqualTo("org-456");
        assertThat(decoded.getClaimAsString("branchId")).isEqualTo("branch-789");
        assertThat(decoded.getClaimAsString("productCode")).isEqualTo("HMS");
        assertThat(decoded.getClaimAsStringList("roles")).containsExactly("DOCTOR");
        assertThat((Object) decoded.getClaim("tokenVersion")).isEqualTo(3L);
        assertThat(Duration.between(decoded.getIssuedAt(), decoded.getExpiresAt()))
                .isEqualTo(Duration.ofMinutes(15));
        assertThat(decoded.getId()).isNotBlank();
        assertThat(decoded.getClaims()).doesNotContainKeys("iss", "aud", "email", "patientData");
        assertThat(decoded.getClaims()).doesNotContainKey("refreshGeneration");
    }

    @Test
    void doesNotAddHospitalRefreshGenerationClaimsToPlatformTokens() {
        String token = tokenService.createAccessToken(new JwtAccessTokenClaims(
                "platform-user", "platform-user", null, null, List.of("SUPER_ADMIN"),
                List.of(), 0, "platform-session", null, null));

        assertThat(decoder.decode(token).getClaims()).doesNotContainKey("refreshGeneration");
    }

    @Test
    void honoursConfiguredAccessTokenLifetime() {
        JwtAccessTokenService custom = new JwtAccessTokenService(encoder, Clock.systemUTC(), Duration.ofMinutes(30));

        String token = custom.createAccessToken(new JwtAccessTokenClaims(
                "user-123", "user-123", "org-456", "branch-789", List.of("DOCTOR"), 3));

        var decoded = decoder.decode(token);
        assertThat(custom.accessTokenLifetime()).isEqualTo(Duration.ofMinutes(30));
        assertThat(Duration.between(decoded.getIssuedAt(), decoded.getExpiresAt()))
                .isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    void rejectsNonPositiveAccessTokenLifetime() {
        assertThatThrownBy(() -> new JwtAccessTokenService(encoder, Clock.systemUTC(), Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        String expired = signedToken(keyPair, JWSAlgorithm.RS256,
                Instant.now().minusSeconds(120), Instant.now().minusSeconds(60));

        assertThatThrownBy(() -> decoder.decode(expired)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTokenWithInvalidSignature() throws Exception {
        KeyPair otherKey = rsaKeyPair();
        String token = signedToken(otherKey, JWSAlgorithm.RS256,
                Instant.now().minusSeconds(5), Instant.now().plusSeconds(60));

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsUnexpectedSigningAlgorithm() throws Exception {
        String token = signedToken(keyPair, JWSAlgorithm.RS512,
                Instant.now().minusSeconds(5), Instant.now().plusSeconds(60));

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    private static KeyPair rsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static String signedToken(KeyPair keyPair, JWSAlgorithm algorithm,
                                      Instant issuedAt, Instant expiresAt) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("test-user")
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .jwtID(UUID.randomUUID().toString())
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(algorithm), claims);
        jwt.sign(new RSASSASigner((java.security.interfaces.RSAPrivateKey) keyPair.getPrivate()));
        return jwt.serialize();
    }
}
