package com.hms.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;
import java.time.Instant;

import com.hms.modules.auth.service.AccessContextService;
import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.entity.RefreshToken;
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

    /** Compatibility constructor for focused identity tests that use legacy JWTs without sessionId. */
    public JwtIdentityService(UserRepository users, UserCredentialRepository credentials, AccessContextService contexts) {
        this(users, credentials, contexts, null);
    }

    @Transactional(readOnly = true)
    public AuthenticatedUser authenticate(Jwt jwt) {
        try {
            UUID userId = requiredUuid(jwt.getClaimAsString("userId"));
            if (!userId.toString().equals(jwt.getSubject())) throw invalid();
            UUID organizationId = optionalUuid(jwt.getClaimAsString("organizationId"));
            UUID companyId = requiredUuid(jwt.getClaimAsString("companyId"));
            UUID branchId = optionalUuid(jwt.getClaimAsString("branchId"));
            Object rawVersion = jwt.getClaim("tokenVersion");
            if (!(rawVersion instanceof Number version) || version.longValue() < 0
                    || version.doubleValue() != version.longValue()) throw invalid();
            User user = users.findById(userId).orElseThrow(JwtIdentityService::invalid);
            UserCredential credential = credentials.findByUserId(userId).orElseThrow(JwtIdentityService::invalid);
            String sessionId = jwt.getClaimAsString("sessionId");
            if (sessionId != null) {
                if (refreshTokens == null) throw invalid();
                UUID sessionUuid = requiredUuid(sessionId);
                RefreshToken session = refreshTokens.findById(sessionUuid).orElseThrow(JwtIdentityService::invalid);
                Instant now = Instant.now();
                if (!userId.equals(session.getUserId()) || session.getRevokedAt() != null
                        || (session.getAbsoluteExpiresAt() != null && !session.getAbsoluteExpiresAt().isAfter(now))
                        || (session.getIdleExpiresAt() != null && !session.getIdleExpiresAt().isAfter(now))) {
                    throw invalid();
                }
            }
            if (!"ACTIVE".equals(user.getStatus()) || !Objects.equals(organizationId, user.getOrganizationId())
                    || credential.getTokenVersion() != version.longValue()) throw invalid();
            AccessContextService.UserAccessContext context = contexts.resolve(user, branchId);
            if (!companyId.equals(context.companyId()) || !Objects.equals(branchId, context.branchId())) throw invalid();
            return new AuthenticatedUser(userId, companyId, organizationId, branchId,
                    context.roles(), context.permissions(), version.longValue());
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
    private static InvalidBearerTokenException invalid() {
        return new InvalidBearerTokenException("Access token is invalid or no longer authorized");
    }
}
