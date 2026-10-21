package com.hms.common.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.UUID;

@Configuration
public class JwtKeyConfiguration {

    private static final int MINIMUM_RSA_KEY_SIZE = 2048;
    private static final String PRIVATE_KEY_PROPERTY = "hms.security.jwt.private-key-location";

    @Bean
    KeyPair jwtKeyPair(Environment environment, ResourceLoader resourceLoader) {
        String location = environment.getProperty(PRIVATE_KEY_PROPERTY, "").trim();
        if (location.isEmpty()) {
            boolean productionProfile = environment.acceptsProfiles(Profiles.of("prod", "staging"));
            boolean localProfile = environment.acceptsProfiles(Profiles.of("dev", "test"));
            if (localProfile && !productionProfile) {
                return generateEphemeralDevelopmentKeyPair();
            }
            throw new IllegalStateException("JWT signing key is required; configure " + PRIVATE_KEY_PROPERTY + ".");
        }

        try {
            Resource resource = resourceLoader.getResource(location);
            byte[] pemBytes;
            try (var input = resource.getInputStream()) {
                pemBytes = input.readAllBytes();
            }
            String pem = new String(pemBytes, StandardCharsets.US_ASCII);
            String encoded = pem.replaceAll("-----BEGIN PRIVATE KEY-----", "")
                    .replaceAll("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] keyBytes = Base64.getDecoder().decode(encoded);
            RSAPrivateKey privateKey = (RSAPrivateKey) KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(keyBytes));
            if (!(privateKey instanceof RSAPrivateCrtKey crtKey)) {
                throw new IllegalStateException("Configured JWT key must be an RSA CRT PKCS#8 private key.");
            }
            if (privateKey.getModulus().bitLength() < MINIMUM_RSA_KEY_SIZE) {
                throw new IllegalStateException("Configured JWT RSA key must be at least 2048 bits.");
            }
            RSAPublicKey publicKey = (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(crtKey.getModulus(), crtKey.getPublicExponent()));
            return new KeyPair(publicKey, privateKey);
        } catch (IOException | GeneralSecurityException | IllegalArgumentException | ClassCastException exception) {
            throw new IllegalStateException(
                    "Configured JWT key is invalid or unreadable; provide an unencrypted PKCS#8 RSA private key of at least 2048 bits.");
        }
    }

    @Bean
    JwtEncoder jwtEncoder(KeyPair jwtKeyPair) {
        RSAPublicKey publicKey = (RSAPublicKey) jwtKeyPair.getPublic();
        RSAPrivateKey privateKey = (RSAPrivateKey) jwtKeyPair.getPrivate();
        RSAKey rsaKey = new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .keyID(UUID.randomUUID().toString())
                .build();
        JWKSource<SecurityContext> jwkSource = new ImmutableJWKSet<>(new JWKSet(rsaKey));
        return new NimbusJwtEncoder(jwkSource);
    }

    @Bean
    JwtDecoder jwtDecoder(KeyPair jwtKeyPair) {
        return NimbusJwtDecoder.withPublicKey((RSAPublicKey) jwtKeyPair.getPublic())
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
    }

    private KeyPair generateEphemeralDevelopmentKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(MINIMUM_RSA_KEY_SIZE);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not initialize local development JWT signing key.");
        }
    }
}
