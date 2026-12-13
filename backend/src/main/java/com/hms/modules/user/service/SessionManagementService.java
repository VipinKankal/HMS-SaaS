package com.hms.modules.user.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.LoginAuditService;
import com.hms.modules.auth.dto.response.SessionResponse;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.repository.RefreshTokenRepository;
/**
 * Session lifecycle for the authenticated user (spec 39). Refresh tokens double as
 * server-side session records; owner-scoped listing and revocation never reveal another
 * user's session existence. Revoking a single session revokes its refresh token — the
 * short-lived access JWT (≈15 min) expires on its own, while {@code logout-all} also bumps
 * the credential token version to invalidate every outstanding access token immediately.
 */
@Service
public class SessionManagementService {

    private final RefreshTokenRepository refreshTokens;
    private final UserService userService;
    private final LoginAuditService loginAuditService;
    private final RefreshTokenService refreshTokenService;

    public SessionManagementService(RefreshTokenRepository refreshTokens,
                                    UserService userService,
                                    LoginAuditService loginAuditService,
                                    RefreshTokenService refreshTokenService) {
        this.refreshTokens = refreshTokens;
        this.userService = userService;
        this.loginAuditService = loginAuditService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> listSessions(UUID userId) {
        return listSessions(userId, null);
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> listSessions(UUID userId, UUID currentSessionId) {
        Instant now = Instant.now();
        return refreshTokens.findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(userId).stream()
                .filter(token -> token.getExpiresAt() != null && token.getExpiresAt().isAfter(now))
                .map(token -> SessionResponse.from(token, currentSessionId))
                .toList();
    }

    @Transactional
    public void revokeSession(UUID userId, UUID sessionId) {
        if (userService.require(userId).getOrganizationId() == null) {
            RefreshToken token = refreshTokens.findByIdForUpdate(sessionId)
                    .orElseThrow(SessionManagementService::notFound);
            if (!userId.equals(token.getUserId())) throw notFound();
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(Instant.now());
                refreshTokens.save(token);
            }
        } else if (!refreshTokenService.revokeHospitalSessionCanonical(userId, sessionId)) {
            throw notFound();
        }
        loginAuditService.record(userId, null, null, "SESSION_REVOKE", true, null);
    }

    @Transactional
    public void logoutAll(UUID userId) {
        if (userService.require(userId).getOrganizationId() == null) {
            Instant now = Instant.now();
            for (RefreshToken token : refreshTokens.findByUserIdAndRevokedAtIsNull(userId)) {
                token.setRevokedAt(now);
                refreshTokens.save(token);
            }
        } else {
            refreshTokenService.revokeAllHospitalCanonical(userId);
        }
        userService.revokeAccessTokens(userId);
        loginAuditService.record(userId, null, null, "LOGOUT_ALL", true, null);
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("SESSION_NOT_FOUND", "Session not found");
    }
}
