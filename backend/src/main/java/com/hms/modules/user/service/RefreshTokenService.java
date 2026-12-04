package com.hms.modules.user.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import java.util.Optional;

import com.hms.common.exception.UnauthorizedException;
import com.hms.common.web.ClientRequestContext;
import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
/**
 * Issues, rotates and revokes hashed refresh tokens. Raw tokens are never persisted.
 */
@Service
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration SUPER_ADMIN_IDLE_TIMEOUT = Duration.ofMinutes(15);
    private static final Duration SUPER_ADMIN_ABSOLUTE_TIMEOUT = Duration.ofHours(8);

    private final RefreshTokenRepository repository;
    private final Duration lifetime;
    private final UserCredentialRepository credentials;

    public RefreshTokenService(RefreshTokenRepository repository,
                               @Value("${hms.security.refresh-token-lifetime-days:30}") long lifetimeDays,
                               UserCredentialRepository credentials) {
        this.repository = repository;
        this.credentials = credentials;
        if (lifetimeDays < 1 || lifetimeDays > 90) throw new IllegalArgumentException("Refresh lifetime must be 1 to 90 days");
        this.lifetime = Duration.ofDays(lifetimeDays);
    }

    @Transactional
    public IssuedRefreshToken issue(UUID userId) {
        return issue(userId, null);
    }

    @Transactional
    public IssuedRefreshToken issueSuperAdmin(UUID userId) {
        return issue(userId, Instant.now().plus(SUPER_ADMIN_ABSOLUTE_TIMEOUT));
    }

    private IssuedRefreshToken issue(UUID userId, Instant absoluteExpiry) {
        String raw = generateRawToken();
        Instant now = Instant.now();
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setTokenVersion(credentials.findByUserIdForUpdate(userId).orElseThrow(RefreshTokenService::invalid).getTokenVersion());
        token.setTokenHash(hash(raw));
        token.setExpiresAt(now.plus(lifetime));
        token.setCreatedAt(now);
        token.setLastUsedAt(now);
        token.setAbsoluteExpiresAt(absoluteExpiry);
        token.setIdleExpiresAt(absoluteExpiry == null ? null : now.plus(SUPER_ADMIN_IDLE_TIMEOUT));
        token.setLastActivityAt(absoluteExpiry == null ? null : now);
        token.setIpAddress(ClientRequestContext.currentIp());
        token.setUserAgent(ClientRequestContext.currentUserAgent());
        repository.save(token);
        return new IssuedRefreshToken(raw, token.getExpiresAt(), token.getId());
    }

    @Transactional
    public RefreshToken requireActive(String rawToken) {
        return requireActive(rawToken, true);
    }

    @Transactional
    public RefreshToken requireActiveForRefresh(String rawToken) {
        return requireActive(rawToken, false);
    }

    private RefreshToken requireActive(String rawToken, boolean updateActivity) {
        RefreshToken token = repository.findByTokenHashForUpdate(hash(rawToken))
                .orElseThrow(() -> new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID",
                        "Refresh token is invalid"));
        if (token.getRevokedAt() != null) {
            throw new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Refresh token has been revoked");
        }
        if (token.getExpiresAt() == null || !token.getExpiresAt().isAfter(Instant.now())) {
            throw new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Refresh token has expired");
        }
        Instant now = Instant.now();
        if (token.getAbsoluteExpiresAt() != null && !token.getAbsoluteExpiresAt().isAfter(now)) {
            revokeEntity(token);
            throw new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Session has expired");
        }
        if (token.getIdleExpiresAt() != null && !token.getIdleExpiresAt().isAfter(now)) {
            revokeEntity(token);
            throw new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Session has expired");
        }
        if (updateActivity && token.getAbsoluteExpiresAt() != null) {
            token.setLastActivityAt(now);
            token.setIdleExpiresAt(now.plus(SUPER_ADMIN_IDLE_TIMEOUT));
            repository.save(token);
        }
        UserCredential credential = credentials.findByUserIdForUpdate(token.getUserId()).orElseThrow(RefreshTokenService::invalid);
        if (token.getTokenVersion() != credential.getTokenVersion()) throw invalid();
        return token;
    }

    @Transactional
    public IssuedRefreshToken rotate(RefreshToken current) {
        current = repository.findByTokenHashForUpdate(current.getTokenHash()).orElseThrow(RefreshTokenService::invalid);
        if (current.getRevokedAt() != null || current.getExpiresAt() == null
                || !current.getExpiresAt().isAfter(Instant.now())) throw invalid();
        Instant now = Instant.now();
        if ((current.getAbsoluteExpiresAt() != null && !current.getAbsoluteExpiresAt().isAfter(now))
                || (current.getIdleExpiresAt() != null && !current.getIdleExpiresAt().isAfter(now))) {
            revokeEntity(current);
            throw invalid();
        }
        UserCredential credential = credentials.findByUserIdForUpdate(current.getUserId()).orElseThrow(RefreshTokenService::invalid);
        if (credential.getTokenVersion() != current.getTokenVersion()) throw invalid();
        revokeEntity(current);
        return current.getAbsoluteExpiresAt() == null
                ? issue(current.getUserId())
                : issue(current.getUserId(), current.getAbsoluteExpiresAt());
    }

    @Transactional
    public void revoke(String rawToken) {
        repository.findByTokenHash(hash(rawToken)).ifPresent(this::revokeEntity);
    }

    @Transactional(readOnly = true)
    public Optional<RefreshToken> findForLogout(String rawToken) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 1024) {
            return Optional.empty();
        }
        return repository.findByTokenHash(hash(rawToken));
    }

    @Transactional
    public void revokeAll(UUID userId) {
        repository.findByUserIdAndRevokedAtIsNull(userId).forEach(this::revokeEntity);
    }

    private void revokeEntity(RefreshToken token) {
        if (token.getRevokedAt() == null) {
            token.setRevokedAt(Instant.now());
            repository.save(token);
        }
    }

    private static String generateRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String rawToken) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 1024) throw invalid();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    public record IssuedRefreshToken(String rawToken, Instant expiresAt, UUID sessionId) {
        public IssuedRefreshToken(String rawToken, Instant expiresAt) {
            this(rawToken, expiresAt, null);
        }
        @Override public String toString() { return "IssuedRefreshToken[redacted]"; }
    }

    private static UnauthorizedException invalid() {
        return new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Refresh token is invalid");
    }
}
