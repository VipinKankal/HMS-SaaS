package com.hms.security.rbac.service;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.security.rbac.dto.request.UserRoleAssignmentRequest;
import com.hms.security.rbac.dto.response.UserRoleResponse;
import com.hms.security.rbac.entity.Permission;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.entity.UserRole;
import com.hms.security.rbac.repository.PermissionRepository;
import com.hms.security.rbac.repository.RolePermissionRepository;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
/**
 * Assigns and removes roles for users, enforcing organization consistency.
 */
@Service
public class UserRoleService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String MODULE = "RBAC";

    /** Role codes that only a platform super administrator may assign. */
    private static final java.util.Set<String> PRIVILEGED_ROLE_CODES = java.util.Set.of(
            "SUPER_ADMIN", "HOSPITAL_OWNER", "HOSPITAL_ADMIN");

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final RolePermissionRepository rolePermissions;
    private final PermissionRepository permissions;

    public UserRoleService(UserRepository userRepository,
                           RoleRepository roleRepository,
                           UserRoleRepository userRoleRepository,
                           AuthorizationService authorizationService,
                           AuditService auditService, RolePermissionRepository rolePermissions,
                           PermissionRepository permissions) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.rolePermissions = rolePermissions;
        this.permissions = permissions;
    }

    @Transactional
    public UserRoleResponse assign(UUID userId, UserRoleAssignmentRequest request) {
        authorizationService.requirePermission("ROLE_ASSIGN");
        User targetUser = requireUser(userId);
        Role role = requireRole(request.roleId());
        if (!STATUS_ACTIVE.equals(role.getStatus())) {
            throw new BusinessValidationException("ROLE_INACTIVE", "Only active roles can be assigned");
        }
        if (!authorizationService.hasRole("SUPER_ADMIN")) {
            var grantIds = rolePermissions.findByRoleId(role.getId()).stream().map(value -> value.getPermissionId()).distinct().toList();
            var grants = permissions.findAllById(grantIds);
            if (grants.size() != grantIds.size()) throw new BusinessValidationException("ROLE_PERMISSIONS_INVALID", "Role contains unavailable permissions");
            for (Permission grant : grants) {
                if (!STATUS_ACTIVE.equals(grant.getStatus())) throw new BusinessValidationException("ROLE_PERMISSIONS_INVALID", "Role contains inactive permissions");
                authorizationService.requirePermission(grant.getCode());
            }
        }
        if (request.branchId() != null && !authorizationService.hasRole("SUPER_ADMIN")
                && !request.branchId().equals(authorizationService.requireBranchId())) {
            throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        }
        if (role.getOrganizationId() != null
                && !role.getOrganizationId().equals(targetUser.getOrganizationId())) {
            throw new BusinessValidationException("ROLE_ORGANIZATION_MISMATCH",
                    "Role belongs to a different organization than the target user");
        }
        if (userRoleRepository.existsByUserIdAndRoleIdAndStatus(userId, role.getId(), STATUS_ACTIVE)) {
            throw new ConflictException("USER_ROLE_EXISTS", "User already has this role");
        }
        Instant now = Instant.now();
        UserRole entity = new UserRole();
        entity.setUserId(userId);
        entity.setRoleId(role.getId());
        entity.setOrganizationId(targetUser.getOrganizationId());
        entity.setBranchId(request.branchId());
        entity.setStatus(STATUS_ACTIVE);
        entity.setAssignedAt(now);
        entity.setAssignedBy(authorizationService.currentUserId());
        UserRole saved;
        try {
            saved = userRoleRepository.save(entity);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            var existing = userRoleRepository.findFirstByUserIdAndRoleIdAndStatus(userId, role.getId(), STATUS_ACTIVE);
            if (existing.isPresent()) {
                saved = existing.get();
            } else {
                throw e;
            }
        }
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_ROLE_ASSIGN", "UserRole", saved.getId()));
        return toResponse(saved);
    }

    @Transactional
    public void remove(UUID userId, UUID roleId) {
        authorizationService.requirePermission("ROLE_REMOVE");
        requireUser(userId);
        requireRole(roleId);
        UserRole assignment = userRoleRepository
                .findFirstByUserIdAndRoleIdAndStatus(userId, roleId, STATUS_ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("USER_ROLE_NOT_FOUND",
                        "User does not have this role"));
        userRoleRepository.delete(assignment);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_ROLE_REMOVE", "UserRole", assignment.getId()));
    }

    private User requireUser(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() ->
                new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
        if (!authorizationService.hasRole("SUPER_ADMIN")) authorizationService.requireOrganizationMatch(user.getOrganizationId());
        return user;
    }

    private Role requireRole(UUID roleId) {
        Role role = roleRepository.findById(roleId).orElseThrow(() ->
                new ResourceNotFoundException("ROLE_NOT_FOUND", "Role not found"));
        if (PRIVILEGED_ROLE_CODES.contains(role.getCode() == null ? "" : role.getCode())) {
            authorizationService.requireRole("SUPER_ADMIN");
        }
        if (!authorizationService.hasRole("SUPER_ADMIN") && role.getOrganizationId() != null) authorizationService.requireOrganizationMatch(role.getOrganizationId());
        return role;
    }

    private static UserRoleResponse toResponse(UserRole entity) {
        return new UserRoleResponse(
                entity.getId(),
                entity.getUserId(),
                entity.getRoleId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getStatus(),
                entity.getAssignedAt());
    }
}
