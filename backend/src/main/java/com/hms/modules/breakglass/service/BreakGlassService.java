package com.hms.modules.breakglass.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.breakglass.BreakGlassScope;
import com.hms.modules.breakglass.dto.request.BreakGlassRequest;
import com.hms.modules.breakglass.dto.response.BreakGlassGrantResponse;
import com.hms.modules.breakglass.entity.BreakGlassGrant;
import com.hms.modules.breakglass.repository.BreakGlassGrantRepository;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
/**
 * Break-glass emergency access (spec §72-73). A grant is explicit, reason-bound, time-boxed and
 * read-only, and every step (grant, use, revoke) is written to the append-only audit log. It is
 * deliberately <em>not</em> a role-permission bypass: requesting one still requires the
 * {@code BREAK_GLASS_REQUEST} permission, and an active grant only unlocks scoped read-only access.
 */
@Service
public class BreakGlassService {

    public static final String PERMISSION_REQUEST = "BREAK_GLASS_REQUEST";
    private static final String MODULE = "SECURITY";
    private static final String ENTITY_TYPE = "break_glass_grants";

    private final BreakGlassGrantRepository repository;
    private final AuthorizationService authorization;
    private final AuditService auditService;
    private final int defaultTtlMinutes;
    private final int minTtlMinutes;
    private final int maxTtlMinutes;

    public BreakGlassService(BreakGlassGrantRepository repository,
                             AuthorizationService authorization,
                             AuditService auditService,
                             @Value("${hms.security.break-glass.default-ttl-minutes:30}") int defaultTtlMinutes,
                             @Value("${hms.security.break-glass.min-ttl-minutes:15}") int minTtlMinutes,
                             @Value("${hms.security.break-glass.max-ttl-minutes:60}") int maxTtlMinutes) {
        this.repository = repository;
        this.authorization = authorization;
        this.auditService = auditService;
        this.defaultTtlMinutes = defaultTtlMinutes;
        this.minTtlMinutes = minTtlMinutes;
        this.maxTtlMinutes = maxTtlMinutes;
    }

    @Transactional
    public BreakGlassGrantResponse grant(UUID userId, BreakGlassRequest request) {
        authorization.requirePermission(PERMISSION_REQUEST);
        String reason = requireReason(request.reason());
        int ttl = resolveTtl(request.ttlMinutes());
        Instant now = Instant.now();
        BreakGlassGrant grant = new BreakGlassGrant();
        grant.setUserId(userId);
        grant.setScope(BreakGlassScope.AUDIT_READ);
        grant.setReason(reason);
        grant.setGrantedAt(now);
        grant.setExpiresAt(now.plus(Duration.ofMinutes(ttl)));
        grant.setCreatedAt(now);
        grant.setUpdatedAt(now);
        repository.save(grant);
        audit("BREAK_GLASS_GRANTED", grant, Map.of(
                "scope", grant.getScope().name(),
                "reason", reason,
                "durationMinutes", ttl,
                "expiresAt", grant.getExpiresAt().toString()));
        return BreakGlassGrantResponse.from(grant);
    }

    @Transactional(readOnly = true)
    public List<BreakGlassGrantResponse> activeGrants(UUID userId) {
        return repository.findByUserIdAndRevokedAtIsNullAndExpiresAtAfterOrderByGrantedAtDesc(userId, Instant.now())
                .stream().map(BreakGlassGrantResponse::from).toList();
    }

    @Transactional
    public void revoke(UUID userId, UUID grantId) {
        authorization.requirePermission(PERMISSION_REQUEST);
        BreakGlassGrant grant = repository.findById(grantId)
                .filter(existing -> existing.getUserId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("BREAK_GLASS_NOT_FOUND",
                        "Break-glass grant not found"));
        if (grant.getRevokedAt() != null) {
            return;
        }
        grant.setRevokedAt(Instant.now());
        grant.setUpdatedAt(Instant.now());
        repository.save(grant);
        audit("BREAK_GLASS_REVOKED", grant, Map.of(
                "scope", grant.getScope().name(),
                "reason", grant.getReason()));
    }

    @Transactional(readOnly = true)
    public BreakGlassGrant requireActiveGrant(UUID userId, BreakGlassScope scope) {
        List<BreakGlassGrant> active = repository
                .findByUserIdAndScopeAndRevokedAtIsNullAndExpiresAtAfterOrderByGrantedAtDesc(userId, scope, Instant.now());
        if (active.isEmpty()) {
            throw new AuthorizationException("BREAK_GLASS_REQUIRED", "An active break-glass grant is required");
        }
        return active.get(0);
    }

    /**
     * Verifies the caller has an active grant for the given scope. Used by controllers to enforce
     * break-glass access on specific endpoints.
     */
    public void enforceBreakGlassAccess(BreakGlassScope scope) {
        requireActiveGrant(authorization.currentUserId(), scope);
    }

    private void audit(String action, BreakGlassGrant grant, Map<String, Object> details) {
        auditService.record(AuditService.AuditEntry.of(MODULE, action, ENTITY_TYPE, grant.getId())
                .withSnapshot(null, details));
    }

    private static String requireReason(String reason) {
        String trimmed = reason == null ? "" : reason.trim();
        if (trimmed.length() < 10 || trimmed.length() > 1000) {
            throw new BusinessValidationException("BREAK_GLASS_REASON_REQUIRED",
                    "A break-glass reason of 10-1000 characters is required");
        }
        return trimmed;
    }

    private int resolveTtl(Integer requested) {
        int ttl = requested == null ? defaultTtlMinutes : requested;
        if (ttl < minTtlMinutes || ttl > maxTtlMinutes) {
            throw new BusinessValidationException("BREAK_GLASS_TTL_INVALID",
                    "Break-glass duration must be between " + minTtlMinutes + " and " + maxTtlMinutes + " minutes");
        }
        return ttl;
    }
}