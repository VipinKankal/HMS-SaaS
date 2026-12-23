package com.hms.modules.staff.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.security.AuthorizationService;
import com.hms.modules.staff.dto.request.StaffAccountStatusRequest;
import com.hms.modules.staff.dto.response.StaffAccountAccessResponse;
import com.hms.modules.staff.dto.response.StaffInvitationResponse;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.service.PasswordResetService;
import com.hms.modules.user.service.SessionManagementService;
import com.hms.modules.user.service.UserService;

/**
 * Login-account access control for staff: suspend, disable, reactivate, unlock, revoke sessions and
 * trigger password resets. Employment status and login-account status are independent; a suspended
 * or disabled account immediately loses access because its refresh sessions are revoked and its
 * outstanding access tokens are invalidated via the credential token version.
 */
@Service
public class StaffAccessService {

    public static final String STATUS_PENDING_ACTIVATION = "PENDING_ACTIVATION";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_SUSPENDED = "SUSPENDED";
    public static final String STATUS_DISABLED = "DISABLED";

    private static final String AUDIT_MODULE = "STAFF";
    private static final String ENTITY_TYPE = "User";

    private final StaffScopeService scope;
    private final StaffTargetGuard guard;
    private final UserService userService;
    private final UserCredentialRepository credentialRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final SessionManagementService sessionManagementService;
    private final PasswordResetService passwordResetService;
    private final StaffInvitationService invitationService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public StaffAccessService(StaffScopeService scope,
                              StaffTargetGuard guard,
                              UserService userService,
                              UserCredentialRepository credentialRepository,
                              RefreshTokenRepository refreshTokenRepository,
                              SessionManagementService sessionManagementService,
                              PasswordResetService passwordResetService,
                              StaffInvitationService invitationService,
                              AuthorizationService authorizationService,
                              AuditService auditService) {
        this.scope = scope;
        this.guard = guard;
        this.userService = userService;
        this.credentialRepository = credentialRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.sessionManagementService = sessionManagementService;
        this.passwordResetService = passwordResetService;
        this.invitationService = invitationService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public StaffAccountAccessResponse getAccess(UUID staffId) {
        authorizationService.requirePermission("USER_VIEW");
        User staff = scope.requireStaff(staffId);
        return toResponse(staff);
    }

    @Transactional
    public StaffAccountAccessResponse updateAccountStatus(UUID staffId, StaffAccountStatusRequest request) {
        String target = request.status().toUpperCase(java.util.Locale.ROOT);
        boolean hospitalOwner = authorizationService.hasRole("HOSPITAL_OWNER");
        User staff = scope.requireStaff(staffId);
        guard.requireNonPrivilegedTarget(staff);
        guard.requireNotSelf(staff);
        if (STATUS_SUSPENDED.equals(target)) {
            // A Hospital Owner or Hospital Admin may suspend a staff account
            // in their authorized scope, but never themselves. A reason is
            // mandatory for the audit trail.
            authorizationService.requireAnyRole("HOSPITAL_OWNER", "HOSPITAL_ADMIN");
        }
        if (STATUS_ACTIVE.equals(target)) {
            authorizationService.requirePermission("USER_UPDATE");
        } else if (!hospitalOwner) {
            authorizationService.requirePermission("USER_DISABLE");
        }
        if (STATUS_SUSPENDED.equals(target) && (request.reason() == null || request.reason().isBlank())) {
            throw new BusinessValidationException("SUSPENSION_REMARK_REQUIRED",
                    "A suspension remark is required");
        }

        String current = staff.getAccountStatus();
        switch (target) {
            case STATUS_SUSPENDED, STATUS_DISABLED -> {
                if (STATUS_PENDING_ACTIVATION.equals(current) && STATUS_SUSPENDED.equals(target)) {
                    staff.setAccountStatus(STATUS_SUSPENDED);
                } else if (STATUS_PENDING_ACTIVATION.equals(current)) {
                    staff.setAccountStatus(STATUS_DISABLED);
                } else {
                    staff.setAccountStatus(target);
                }
                userService.setAccountStatus(staffId, staff.getAccountStatus());
                sessionManagementService.logoutAll(staffId);
            }
            case STATUS_ACTIVE -> {
                if (!STATUS_SUSPENDED.equals(current) && !STATUS_DISABLED.equals(current)) {
                    throw new BusinessValidationException("ACCOUNT_STATUS_TRANSITION_INVALID",
                            "Only a suspended or disabled account can be reactivated");
                }
                if (credentialRepository.findByUserId(staffId).isEmpty()) {
                    throw new BusinessValidationException("ACCOUNT_NOT_ACTIVATED",
                            "This account has not completed invitation acceptance yet");
                }
                userService.setAccountStatus(staffId, STATUS_ACTIVE);
            }
            default -> throw new BusinessValidationException("ACCOUNT_STATUS_INVALID",
                    "Unsupported account status: " + request.status());
        }

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "STAFF_ACCOUNT_STATUS_CHANGED", ENTITY_TYPE, staffId)
                .withOrganization(staff.getOrganizationId())
                .withSnapshot(java.util.Map.of("from", current == null ? "" : current),
                        java.util.Map.of("to", staff.getAccountStatus(),
                                "ownerRemark", request.reason() == null ? "" : request.reason().trim())));

        return toResponse(scope.requireStaff(staffId));
    }

    @Transactional
    public StaffAccountAccessResponse unlock(UUID staffId) {
        authorizationService.requirePermission("USER_UPDATE");
        User staff = scope.requireStaff(staffId);
        guard.requireNonPrivilegedTarget(staff);
        if (credentialRepository.findByUserId(staffId).isEmpty()) {
            throw new BusinessValidationException("ACCOUNT_NOT_ACTIVATED",
                    "This account has not completed invitation acceptance yet");
        }
        userService.unlockAccount(staffId);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "STAFF_ACCOUNT_UNLOCKED", ENTITY_TYPE, staffId)
                .withOrganization(staff.getOrganizationId()));
        return toResponse(scope.requireStaff(staffId));
    }

    /** Triggers a password reset email; the reset secret is never returned to the caller. */
    @Transactional
    public void sendPasswordReset(UUID staffId) {
        authorizationService.requirePermission("USER_UPDATE");
        User staff = scope.requireStaff(staffId);
        guard.requireNonPrivilegedTarget(staff);
        guard.requireNotSelf(staff);
        if (!STATUS_ACTIVE.equals(staff.getAccountStatus())
                || credentialRepository.findByUserId(staffId).isEmpty()) {
            throw new ConflictException("ACCOUNT_NOT_ACTIVATED",
                    "This account is not activated. Use Resend activation invitation instead.");
        }
        if (!passwordResetService.requestHospitalOtp(staff.getOrganizationId(), staff.getEmail())) {
            throw new ConflictException("PASSWORD_RESET_CODE_NOT_SENT",
                    "A reset code could not be sent. Check the account status or wait before retrying.");
        }
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "STAFF_PASSWORD_RESET_REQUESTED", ENTITY_TYPE, staffId)
                .withOrganization(staff.getOrganizationId()));
    }

    @Transactional
    public StaffInvitationResponse resendActivationInvitation(UUID staffId) {
        authorizationService.requirePermission("USER_UPDATE");
        User staff = scope.requireStaff(staffId);
        guard.requireNonPrivilegedTarget(staff);
        guard.requireNotSelf(staff);
        return invitationService.resendForStaff(staffId);
    }

    @Transactional
    public StaffAccountAccessResponse revokeSessions(UUID staffId) {
        authorizationService.requirePermission("USER_UPDATE");
        User staff = scope.requireStaff(staffId);
        guard.requireNonPrivilegedTarget(staff);
        sessionManagementService.logoutAll(staffId);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "STAFF_SESSIONS_REVOKED", ENTITY_TYPE, staffId)
                .withOrganization(staff.getOrganizationId()));
        return toResponse(scope.requireStaff(staffId));
    }

    private StaffAccountAccessResponse toResponse(User staff) {
        Instant now = Instant.now();
        UserCredential credential = credentialRepository.findByUserId(staff.getId()).orElse(null);
        boolean locked = credential != null && credential.getLockedUntil() != null
                && credential.getLockedUntil().isAfter(now);
        int activeSessions = (int) refreshTokenRepository
                .findByUserIdAndRevokedAtIsNull(staff.getId()).stream()
                .filter(token -> token.getExpiresAt() != null && token.getExpiresAt().isAfter(now))
                .count();
        return new StaffAccountAccessResponse(
                staff.getId(),
                staff.getStatus(),
                staff.getAccountStatus(),
                locked,
                activeSessions,
                staff.getLastLoginAt(),
                staff.getUpdatedAt());
    }
}
