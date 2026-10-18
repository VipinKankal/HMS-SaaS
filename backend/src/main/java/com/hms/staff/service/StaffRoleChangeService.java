package com.hms.staff.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.hms.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.security.AuthorizationService;
import com.hms.rbac.entity.Role;
import com.hms.rbac.entity.UserRole;
import com.hms.rbac.repository.RoleRepository;
import com.hms.rbac.repository.UserRoleRepository;
import com.hms.rbac.service.TenantRoleProvisioner;
import com.hms.staff.dto.request.StaffRoleChangeRequest;
import com.hms.staff.dto.response.StaffRoleOption;
import com.hms.user.entity.User;
import com.hms.user.entity.UserBranch;
import com.hms.user.repository.UserBranchRepository;
import com.hms.user.service.SessionManagementService;

/**
 * Authorized staff role changes. A hospital administrator may only move a staff member between the
 * approved staff roles; privileged roles ({@code SUPER_ADMIN}, {@code HOSPITAL_OWNER},
 * {@code HOSPITAL_ADMIN}) are never assignable here and can only be granted by a platform super
 * administrator through the privileged RBAC surface. A role change invalidates existing sessions so
 * the new permission set takes effect immediately.
 */
@Service
public class StaffRoleChangeService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";
    private static final String AUDIT_MODULE = "STAFF_ROLE";
    private static final String ENTITY_TYPE = "UserRole";

    private final StaffScopeService scope;
    private final StaffTargetGuard guard;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserBranchRepository userBranchRepository;
    private final TenantRoleProvisioner roleProvisioner;
    private final SessionManagementService sessionManagementService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public StaffRoleChangeService(StaffScopeService scope,
                                  StaffTargetGuard guard,
                                  RoleRepository roleRepository,
                                  UserRoleRepository userRoleRepository,
                                  UserBranchRepository userBranchRepository,
                                  TenantRoleProvisioner roleProvisioner,
                                  SessionManagementService sessionManagementService,
                                  AuthorizationService authorizationService,
                                  AuditService auditService) {
        this.scope = scope;
        this.guard = guard;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.userBranchRepository = userBranchRepository;
        this.roleProvisioner = roleProvisioner;
        this.sessionManagementService = sessionManagementService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<StaffRoleOption> listRoleOptions() {
        authorizationService.requirePermission("USER_VIEW");
        return TenantRoleProvisioner.STAFF_ROLE_CODES.stream()
                .map(code -> new StaffRoleOption(code, displayName(code), "Assignable staff role"))
                .sorted(Comparator.comparing(StaffRoleOption::name))
                .toList();
    }

    @Transactional
    public List<StaffRoleOption> changeRole(UUID staffId, StaffRoleChangeRequest request) {
        authorizationService.requirePermission("USER_UPDATE");
        User staff = scope.requireStaff(staffId);
        guard.requireNonPrivilegedTarget(staff);
        guard.requireNotSelf(staff);

        String roleCode = normalize(request.roleCode());
        UUID organizationId = staff.getOrganizationId();
        Role newRole = roleProvisioner.ensureRole(organizationId, roleCode);

        List<UserRole> currentAssignments = userRoleRepository.findByUserIdAndStatus(staffId, STATUS_ACTIVE);
        Set<String> previousCodes = roleRepository.findByIdIn(
                        currentAssignments.stream().map(UserRole::getRoleId).collect(Collectors.toSet()))
                .stream().map(Role::getCode).collect(Collectors.toSet());

        Instant now = Instant.now();
        UUID actingBranch = currentAssignments.stream().map(UserRole::getBranchId)
                .filter(java.util.Objects::nonNull).findFirst()
                .orElseGet(() -> userBranchRepository.findByUserIdAndStatus(staffId, STATUS_ACTIVE).stream()
                        .map(UserBranch::getBranchId).findFirst()
                        .orElse(authorizationService.currentUser().branch().orElse(null)));

        for (UserRole assignment : currentAssignments) {
            if (assignment.getRoleId().equals(newRole.getId())) {
                continue;
            }
            assignment.setStatus(STATUS_INACTIVE);
            userRoleRepository.save(assignment);
        }
        roleProvisioner.ensureRoleAssignment(staffId, organizationId, newRole.getId(), actingBranch,
                authorizationService.currentUserId());

        sessionManagementService.logoutAll(staffId);

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "STAFF_ROLE_CHANGED", ENTITY_TYPE, staffId)
                .withOrganization(organizationId)
                .withSnapshot(java.util.Map.of("roles", String.join(",", previousCodes)),
                        java.util.Map.of("roles", roleCode)));

        return listRoleOptions();
    }

    private String normalize(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            throw new BusinessValidationException("STAFF_ROLE_REQUIRED", "A staff role is required");
        }
        String normalized = roleCode.trim().toUpperCase(Locale.ROOT);
        if (TenantRoleProvisioner.PRIVILEGED_ROLE_CODES.contains(normalized)) {
            throw new AuthorizationException("ROLE_ASSIGN_FORBIDDEN",
                    "Privileged roles cannot be assigned through staff management");
        }
        if (!TenantRoleProvisioner.isStaffRole(normalized)) {
            throw new BusinessValidationException("STAFF_ROLE_INVALID", "Unsupported staff role: " + normalized);
        }
        return normalized;
    }

    private static String displayName(String code) {
        String[] parts = code.toLowerCase(Locale.ROOT).split("_");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (!builder.isEmpty()) {
                builder.append(' ');
            }
            builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return builder.toString();
    }
}
