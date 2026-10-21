package com.hms.modules.document.service;


import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.document.config.DocumentProperties;
/**
 * Issues and verifies short-lived, signed download tokens for documents (§58).
 *
 * <p>A token binds a document id to an expiry instant and is signed with HMAC-SHA256.
 * It is a capability, not a public URL, and is always short-lived.</p>
 */
@Component
public class DocumentAccessTokenService {

    private static final String INVALID_TOKEN_CODE = "DOCUMENT_ACCESS_DENIED";
    private static final String ALGORITHM = "HmacSHA256";

    private final byte[] secret;
    private final long ttlSeconds;
    private final SecureRandom secureRandom = new SecureRandom();

    public DocumentAccessTokenService(DocumentProperties properties) {
        String configured = properties.getAccessSecret();
        this.secret = configured == null || configured.isBlank()
                ? randomSecret()
                : configured.getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = properties.getAccessTokenTtlSeconds() > 0
                ? properties.getAccessTokenTtlSeconds() : 300;
    }

    /** Issues a token for {@code documentId} and returns the expiry instant. */
    public IssuedToken issue(UUID documentId) {
        Instant expiresAt = Instant.now().plusSeconds(ttlSeconds);
        String payload = documentId + ":" + expiresAt.getEpochSecond();
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String signature = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(sign(encodedPayload));
        return new IssuedToken(encodedPayload + "." + signature, expiresAt);
    }

    /** Verifies {@code token} and returns the bound document id, or throws 401. */
    public UUID verify(String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException(INVALID_TOKEN_CODE, "A document access token is required");
        }
        String[] parts = token.split("\\.");
        if (parts.length != 2) {
            throw new UnauthorizedException(INVALID_TOKEN_CODE, "Document access token is invalid");
        }
        byte[] expected = sign(parts[0]);
        byte[] provided;
        try {
            provided = Base64.getUrlDecoder().decode(parts[1]);
        } catch (IllegalArgumentException exception) {
            throw new UnauthorizedException(INVALID_TOKEN_CODE, "Document access token is invalid");
        }
        if (!MessageDigest.isEqual(expected, provided)) {
            throw new UnauthorizedException(INVALID_TOKEN_CODE, "Document access token is invalid");
        }
        String payload;
        try {
            payload = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            throw new UnauthorizedException(INVALID_TOKEN_CODE, "Document access token is invalid");
        }
        int separator = payload.lastIndexOf(':');
        if (separator <= 0) {
            throw new UnauthorizedException(INVALID_TOKEN_CODE, "Document access token is invalid");
        }
        UUID documentId;
        Instant expiry;
        try {
            documentId = UUID.fromString(payload.substring(0, separator));
            expiry = Instant.ofEpochSecond(Long.parseLong(payload.substring(separator + 1)));
        } catch (RuntimeException exception) {
            throw new UnauthorizedException(INVALID_TOKEN_CODE, "Document access token is invalid");
        }
        if (expiry.isBefore(Instant.now())) {
            throw new UnauthorizedException(INVALID_TOKEN_CODE, "Document access token has expired");
        }
        return documentId;
    }

    private byte[] sign(String value) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception exception) {
            throw new IllegalStateException("Document access token could not be signed", exception);
        }
    }

    private byte[] randomSecret() {
        byte[] generated = new byte[32];
        secureRandom.nextBytes(generated);
        return generated;
    }

    /** A freshly issued token and its expiry. */
    public record IssuedToken(String token, Instant expiresAt) {
    }
}
