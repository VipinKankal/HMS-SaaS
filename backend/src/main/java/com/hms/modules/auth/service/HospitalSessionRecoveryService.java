package com.hms.modules.auth.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;

@Service
public class HospitalSessionRecoveryService {

    private final RefreshTokenRepository refreshTokens;
    private final UserRepository users;
    private final UserCredentialRepository credentials;
    private final AuditService auditService;

    public HospitalSessionRecoveryService(RefreshTokenRepository refreshTokens,
                                          UserRepository users,
                                          UserCredentialRepository credentials,
                                          AuditService auditService) {
        this.refreshTokens = refreshTokens;
        this.users = users;
        this.credentials = credentials;
        this.auditService = auditService;
    }

    @Transactional
    public boolean revoke(UUID sessionId, UUID organizationId, String rawProof) {
        if (sessionId == null || organizationId == null
                || rawProof == null || rawProof.isBlank() || rawProof.length() > 1024) {
            throw invalidProof();
        }

        RefreshToken candidate = refreshTokens.findById(sessionId).orElseThrow(HospitalSessionRecoveryService::invalidProof);
        UUID ownerId = candidate.getUserId();
        User user = users.findByIdForUpdate(ownerId).orElseThrow(HospitalSessionRecoveryService::invalidProof);
        if (!organizationId.equals(user.getOrganizationId())) throw invalidProof();
        UserCredential credential = credentials.findByUserIdForUpdate(ownerId)
                .orElseThrow(HospitalSessionRecoveryService::invalidProof);
        RefreshToken token = refreshTokens.findByIdForUpdate(sessionId)
                .orElseThrow(HospitalSessionRecoveryService::invalidProof);
        if (!ownerId.equals(token.getUserId())) throw invalidProof();

        String suppliedHash = sha256Hex(rawProof);
        String storedHash = token.getRecoverySecretHash();
        Instant now = Instant.now();
        if (storedHash == null
                || token.getRecoveryIssuedAt() == null
                || token.getRecoveryExpiresAt() == null
                || token.getSessionProtocol() != RefreshToken.SessionProtocol.HOSPITAL_V2
                || !token.getRecoveryExpiresAt().isAfter(now)
                || token.getRecoveryExpiresAt().isAfter(token.getRecoveryIssuedAt().plus(java.time.Duration.ofDays(30)))
                || !constantTimeHexEquals(storedHash, suppliedHash)) {
            throw invalidProof();
        }

        if (token.getRevokedAt() != null) {
            return false;
        }
        if (credential.getTokenVersion() == token.getTokenVersion()
                && token.getExpiresAt() != null
                && token.getExpiresAt().isAfter(now)) {
            token.setRevokedAt(now);
            refreshTokens.save(token);
            auditService.recordRecoveryRevocation(organizationId, ownerId, sessionId,
                    Map.of("revokedAt", now.toString()));
            return true;
        }
        throw invalidProof();
    }

    private static boolean constantTimeHexEquals(String left, String right) {
        if (left == null || right == null || left.length() != 64 || right.length() != 64) return false;
        return java.security.MessageDigest.isEqual(
                left.toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8),
                right.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private static UnauthorizedException invalidProof() {
        return new UnauthorizedException(
                "AUTH_RECOVERY_PROOF_INVALID",
                "Recovery logout could not be completed");
    }
}
