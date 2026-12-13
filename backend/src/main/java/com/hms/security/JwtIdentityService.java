package com.hms.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.Duration;

import com.hms.modules.auth.service.AccessContextService;
import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.service.RefreshTokenService;
/** Revalidates current database authority on every authenticated staff request. */
@Service
public class JwtIdentityService {
    private final UserRepository users;
    private final UserCredentialRepository credentials;
    private final AccessContextService contexts;
    private final RefreshTokenRepository refreshTokens;

    @Autowired
    public JwtIdentityService(UserRepository users, UserCredentialRepository credentials, AccessContextService contexts,
                              RefreshTokenRepository refreshTokens) {
        this.users = users;
        this.credentials = credentials;
        this.contexts = contexts;
        this.refreshTokens = refreshTokens;
    }

    /** Compatibility constructor for focused platform identity tests without session validation. */
    public JwtIdentityService(UserRepository users, UserCredentialRepository credentials, AccessContextService contexts) {
        this(users, credentials, contexts, null);
    }

    @Transactional
    public AuthenticatedUser authenticate(Jwt jwt) {
        try {
            UUID userId = requiredUuid(jwt.getClaimAsString("userId"));
            if (!userId.toString().equals(jwt.getSubject())) throw invalid();
            UUID organizationId = optionalUuid(jwt.getClaimAsString("organizationId"));
            UUID branchId = optionalUuid(jwt.getClaimAsString("branchId"));
            ProductCode productCode = organizationId == null ? null : productClaim(jwt);
            Object rawVersion = jwt.getClaim("tokenVersion");
            if (!(rawVersion instanceof Number version) || version.longValue() < 0
                    || version.doubleValue() != version.longValue()) throw invalid();
            String sessionId = jwt.getClaimAsString("sessionId");
            String refreshGeneration = jwt.getClaimAsString("refreshGeneration");
            if (organizationId != null && (sessionId == null || sessionId.isBlank()
                    || refreshGeneration == null || refreshGeneration.isBlank())) {
                throw invalid();
            }
            User user = users.findById(userId).orElseThrow(JwtIdentityService::invalid);
            UserCredential credential = credentials.findByUserId(userId).orElseThrow(JwtIdentityService::invalid);
            UUID sessionUuid = null;
            if (sessionId != null) {
                if (organizationId != null && refreshGeneration == null) throw invalid();
                if (refreshTokens == null) throw invalid();
                sessionUuid = requiredUuid(sessionId);
                RefreshToken session = refreshTokens.findById(sessionUuid).orElseThrow(JwtIdentityService::invalid);
                Instant now = Instant.now();
                if (!userId.equals(session.getUserId())
                        || session.getRevokedAt() != null
                        || (organizationId != null
                                && (session.getExpiresAt() == null || !session.getExpiresAt().isAfter(now)))
                        || (session.getAbsoluteExpiresAt() != null && !session.getAbsoluteExpiresAt().isAfter(now))
                        || (session.getIdleExpiresAt() != null && !session.getIdleExpiresAt().isAfter(now))) {
                    throw invalid();
                }
                if (refreshGeneration != null && !MessageDigest.isEqual(
                        refreshGeneration.getBytes(StandardCharsets.UTF_8),
                        RefreshTokenService.generationFingerprint(session.getTokenHash())
                                .getBytes(StandardCharsets.UTF_8))) {
                    throw invalid();
                }
                if (session.getIdleExpiresAt() != null) {
                    session.setLastActivityAt(now);
                    session.setIdleExpiresAt(now.plus(Duration.ofMinutes(15)));
                    refreshTokens.save(session);
                }
            } else if (refreshGeneration != null) throw invalid();
            if (!Objects.equals(organizationId, user.getOrganizationId())
                    || credential.getTokenVersion() != version.longValue()) throw invalid();
            AccessContextService.UserAccessContext context = contexts.resolve(user, branchId);
            if (!Objects.equals(branchId, context.branchId())) throw invalid();
            return new AuthenticatedUser(userId, organizationId, branchId,
                    context.roles(), context.permissions(), version.longValue(), productCode,
                    sessionUuid, refreshGeneration);
        } catch (IllegalArgumentException | UnauthorizedException exception) {
            throw invalid();
        }
    }

    private static UUID requiredUuid(String value) {
        if (value == null) throw invalid();
        UUID id = UUID.fromString(value);
        if (!id.toString().equals(value)) throw invalid();
        return id;
    }

    private static UUID optionalUuid(String value) { return value == null ? null : requiredUuid(value); }

    private static ProductCode productClaim(Jwt jwt) {
        String raw = jwt.getClaimAsString("productCode");
        ProductCode product = raw == null || raw.isBlank() ? ProductCode.HMS : ProductCode.valueOf(raw);
        if (!product.active()) throw invalid();
        return product;
    }
    private static InvalidBearerTokenException invalid() {
        return new InvalidBearerTokenException("Access token is invalid or no longer authorized");
    }
}
