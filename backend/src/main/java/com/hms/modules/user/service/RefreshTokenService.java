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
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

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
    private static final String GENERATION_DOMAIN = "hms-refresh-generation:";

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
        return issued(raw, token);
    }

    @Transactional
    public RefreshToken requireActive(String rawToken) {
        return requireActive(rawToken, true);
    }

    @Transactional
    public RefreshToken requireActiveForRefresh(String rawToken) {
        return requireActive(rawToken, false);
    }

    @Transactional
    public RefreshToken requireActiveForHospitalRefresh(String rawToken, UUID expectedSessionId) {
        String tokenHash = hash(rawToken);
        Optional<RefreshToken> matched = repository.findByTokenHashForUpdate(tokenHash);
        if (matched.isPresent()) {
            RefreshToken token = matched.get();
            if (!expectedSessionId.equals(token.getId())) throw invalidSession();
            return validateActive(token, false);
        }

        RefreshToken current = repository.findByIdForUpdate(expectedSessionId)
                .orElseThrow(RefreshTokenService::invalidSession);
        validateActive(current, false);
        if (!Objects.equals(current.getTokenHash(), tokenHash)) {
            throw new UnauthorizedException("AUTH_REFRESH_TOKEN_STALE", "Refresh token was already rotated");
        }
        throw invalidSession();
    }

    @Transactional
    public String requireActiveGeneration(UUID sessionId, UUID expectedUserId, String expectedGeneration) {
        if (sessionId == null || expectedUserId == null || expectedGeneration == null || expectedGeneration.isBlank()) {
            throw invalidSession();
        }
        RefreshToken session = repository.findByIdForUpdate(sessionId)
                .orElseThrow(RefreshTokenService::invalidSession);
        if (!expectedUserId.equals(session.getUserId())) throw invalidSession();
        validateActive(session, false);
        String currentGeneration = generationFingerprint(session.getTokenHash());
        if (!MessageDigest.isEqual(expectedGeneration.getBytes(StandardCharsets.UTF_8),
                currentGeneration.getBytes(StandardCharsets.UTF_8))) {
            throw invalidSession();
        }
        return currentGeneration;
    }

    @Transactional
    public RefreshToken requireHospitalLogoutSession(UUID sessionId, String rawRefreshToken) {
        if (sessionId == null || rawRefreshToken == null || rawRefreshToken.isBlank()
                || rawRefreshToken.length() > 1024) {
            throw invalidSession();
        }
        RefreshToken session = repository.findByIdForUpdate(sessionId)
                .orElseThrow(RefreshTokenService::invalidSession);
        String suppliedHash = hash(rawRefreshToken);
        if (!MessageDigest.isEqual(suppliedHash.getBytes(StandardCharsets.UTF_8),
                session.getTokenHash().getBytes(StandardCharsets.UTF_8))) {
            throw invalidSession();
        }
        Instant now = Instant.now();
        if (session.getExpiresAt() == null || !session.getExpiresAt().isAfter(now)
                || (session.getAbsoluteExpiresAt() != null && !session.getAbsoluteExpiresAt().isAfter(now))
                || (session.getIdleExpiresAt() != null && !session.getIdleExpiresAt().isAfter(now))) {
            throw invalidSession();
        }
        if (session.getRevokedAt() == null) {
            UserCredential credential = credentials.findByUserIdForUpdate(session.getUserId())
                    .orElseThrow(RefreshTokenService::invalidSession);
            if (credential.getTokenVersion() != session.getTokenVersion()) throw invalidSession();
        }
        return session;
    }

    private RefreshToken requireActive(String rawToken, boolean updateActivity) {
        RefreshToken token = repository.findByTokenHashForUpdate(hash(rawToken))
                .orElseThrow(() -> new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID",
                        "Refresh token is invalid"));
        return validateActive(token, updateActivity);
    }

    private RefreshToken validateActive(RefreshToken token, boolean updateActivity) {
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
    public IssuedRefreshToken rotateHospitalInPlace(RefreshToken current) {
        RefreshToken locked = repository.findByIdForUpdate(current.getId())
                .orElseThrow(RefreshTokenService::invalidSession);
        if (!Objects.equals(locked.getTokenHash(), current.getTokenHash())
                || locked.getRevokedAt() != null
                || locked.getExpiresAt() == null
                || !locked.getExpiresAt().isAfter(Instant.now())
                || locked.getAbsoluteExpiresAt() != null
                || locked.getIdleExpiresAt() != null) {
            throw invalid();
        }

        UserCredential credential = credentials.findByUserIdForUpdate(locked.getUserId())
                .orElseThrow(RefreshTokenService::invalid);
        if (credential.getTokenVersion() != locked.getTokenVersion()) throw invalid();

        String raw = generateRawToken();
        Instant now = Instant.now();
        locked.setTokenHash(hash(raw));
        locked.setExpiresAt(now.plus(lifetime));
        locked.setLastUsedAt(now);
        repository.save(locked);
        return issued(raw, locked);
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

    public static String generationFingerprint(String storedTokenHash) {
        if (storedTokenHash == null || storedTokenHash.isBlank()) throw invalid();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] fingerprint = digest.digest((GENERATION_DOMAIN + storedTokenHash)
                    .getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(fingerprint);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private static IssuedRefreshToken issued(String raw, RefreshToken token) {
        return new IssuedRefreshToken(raw, token.getExpiresAt(), token.getId(),
                generationFingerprint(token.getTokenHash()));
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

    public record IssuedRefreshToken(String rawToken, Instant expiresAt, UUID sessionId,
                                     String generationFingerprint) {
        public IssuedRefreshToken(String rawToken, Instant expiresAt, UUID sessionId) {
            this(rawToken, expiresAt, sessionId,
                    RefreshTokenService.generationFingerprint(RefreshTokenService.hash(rawToken)));
        }

        public IssuedRefreshToken(String rawToken, Instant expiresAt) {
            this(rawToken, expiresAt, null,
                    RefreshTokenService.generationFingerprint(RefreshTokenService.hash(rawToken)));
        }
        @Override public String toString() { return "IssuedRefreshToken[redacted]"; }
    }

    private static UnauthorizedException invalidSession() {
        return new UnauthorizedException("AUTH_REFRESH_SESSION_INVALID", "Refresh session is invalid");
    }

    private static UnauthorizedException invalid() {
        return new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Refresh token is invalid");
    }
}
