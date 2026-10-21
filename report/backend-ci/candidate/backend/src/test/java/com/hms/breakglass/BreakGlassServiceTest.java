package com.hms.modules.breakglass;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.breakglass.dto.request.BreakGlassRequest;
import com.hms.modules.breakglass.dto.response.BreakGlassGrantResponse;
import com.hms.modules.breakglass.entity.BreakGlassGrant;
import com.hms.modules.breakglass.repository.BreakGlassGrantRepository;
import com.hms.modules.breakglass.service.BreakGlassService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.security.AuthorizationService;
@ExtendWith(MockitoExtension.class)
class BreakGlassServiceTest {

    @Mock private BreakGlassGrantRepository repository;
    @Mock private AuthorizationService authorization;
    @Mock private AuditService auditService;

    private BreakGlassService service() {
        return new BreakGlassService(repository, authorization, auditService, 30, 15, 60);
    }

    @Test
    void grantCreatesTimeBoxedRecordAndAudits() {
        UUID userId = UUID.randomUUID();

        BreakGlassGrantResponse response = service().grant(userId, new BreakGlassRequest("Emergency access required for audit investigation", 20));

        assertThat(response.scope()).isEqualTo(BreakGlassScope.AUDIT_READ.name());
        assertThat(response.reason()).contains("Emergency");
        assertThat(response.expiresAt()).isAfter(response.grantedAt());
        ArgumentCaptor<BreakGlassGrant> captor = ArgumentCaptor.forClass(BreakGlassGrant.class);
        verify(repository).save(captor.capture());
        verify(auditService).record(any());
    }

    @Test
    void grantRejectsShortReasonOrInvalidTtl() {
        UUID userId = UUID.randomUUID();
        assertThatThrownBy(() -> service().grant(userId, new BreakGlassRequest("too short", 30)))
                .isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(() -> service().grant(userId, new BreakGlassRequest("This reason is long enough to be accepted as a valid break-glass justification", 5)))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void requireActiveGrantReturnsFirstActiveWhenPresent() {
        UUID userId = UUID.randomUUID();
        BreakGlassGrant grant = grant(userId, Instant.now().plusSeconds(600));
        when(repository.findByUserIdAndScopeAndRevokedAtIsNullAndExpiresAtAfterOrderByGrantedAtDesc(
                eq(userId), eq(BreakGlassScope.AUDIT_READ), any(Instant.class))).thenReturn(List.of(grant));

        BreakGlassGrant result = service().requireActiveGrant(userId, BreakGlassScope.AUDIT_READ);
        assertThat(result.getId()).isEqualTo(grant.getId());
    }

    @Test
    void requireActiveGrantThrowsWhenMissing() {
        UUID userId = UUID.randomUUID();
        when(repository.findByUserIdAndScopeAndRevokedAtIsNullAndExpiresAtAfterOrderByGrantedAtDesc(
                eq(userId), eq(BreakGlassScope.AUDIT_READ), any(Instant.class))).thenReturn(List.of());

        assertThatThrownBy(() -> service().requireActiveGrant(userId, BreakGlassScope.AUDIT_READ))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void revokeMarksGrantAndAudits() {
        UUID userId = UUID.randomUUID();
        BreakGlassGrant grant = grant(userId, Instant.now().plusSeconds(600));
        when(repository.findById(grant.getId())).thenReturn(Optional.of(grant));

        service().revoke(userId, grant.getId());

        assertThat(grant.getRevokedAt()).isNotNull();
        verify(repository).save(grant);
        verify(auditService).record(any());
    }

    @Test
    void revokeIsSilentWhenAlreadyRevoked() {
        UUID userId = UUID.randomUUID();
        BreakGlassGrant grant = grant(userId, Instant.now().plusSeconds(600));
        grant.setRevokedAt(Instant.now());
        when(repository.findById(grant.getId())).thenReturn(Optional.of(grant));

        service().revoke(userId, grant.getId());
        verify(repository, never()).save(any());
    }

    @Test
    void enforceBreakGlassAccessThrowsWhenNoGrant() {
        UUID userId = UUID.randomUUID();
        when(authorization.currentUserId()).thenReturn(userId);
        when(repository.findByUserIdAndScopeAndRevokedAtIsNullAndExpiresAtAfterOrderByGrantedAtDesc(
                eq(userId), eq(BreakGlassScope.AUDIT_READ), any(Instant.class))).thenReturn(List.of());

        assertThatThrownBy(() -> service().enforceBreakGlassAccess(BreakGlassScope.AUDIT_READ))
                .isInstanceOf(AuthorizationException.class);
    }

    private static BreakGlassGrant grant(UUID userId, Instant expiresAt) {
        BreakGlassGrant grant = new BreakGlassGrant();
        grant.setId(UUID.randomUUID());
        grant.setUserId(userId);
        grant.setScope(BreakGlassScope.AUDIT_READ);
        grant.setReason("Emergency access required for audit investigation");
        grant.setGrantedAt(Instant.now());
        grant.setExpiresAt(expiresAt);
        grant.setCreatedAt(Instant.now());
        grant.setUpdatedAt(Instant.now());
        return grant;
    }
}