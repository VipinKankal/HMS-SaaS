package com.hms.modules.user.service;



import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.user.dto.request.ResetPasswordRequest;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.security.TenantAdministrationAccessService;
import com.hms.modules.master.repository.DepartmentRepository;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.entity.UserRole;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.security.rbac.service.TenantRoleProvisioner;
import com.hms.modules.user.dto.request.UserCreateRequest;
import com.hms.modules.user.dto.request.UserStatusRequest;
import com.hms.modules.user.dto.request.UserUpdateRequest;
import com.hms.modules.user.dto.response.UserBranchSummary;
import com.hms.modules.user.dto.response.UserResponse;
import com.hms.modules.user.dto.response.UserRoleSummary;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserBranch;
import com.hms.modules.user.entity.UserDepartment;
import com.hms.modules.user.mapper.UserMapper;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserDepartmentRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.auth.service.EmailChangeService;
/**
 * Administrative user management: directory access, profile updates, status changes,
 * password resets and branch/department assignments.
 */
@Service
public class UserAdminService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";
    private static final String MODULE = "USER";

    private final UserRepository userRepository;
    private final UserService userService;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserBranchRepository userBranchRepository;
    private final UserDepartmentRepository userDepartmentRepository;
    private final BranchRepository branchRepository;
    private final DepartmentRepository departmentRepository;
    private final AuthorizationService authorizationService;
    private final TenantAdministrationAccessService access;
    private final TenantRoleProvisioner roleProvisioner;
    private final AuditService auditService;
    private final RefreshTokenService refreshTokenService;
    private final EmailChangeService emailChangeService;

    public UserAdminService(UserRepository userRepository,
                            UserService userService,
                            RoleRepository roleRepository,
                            UserRoleRepository userRoleRepository,
                            UserBranchRepository userBranchRepository,
                            UserDepartmentRepository userDepartmentRepository,
                            BranchRepository branchRepository,
                            DepartmentRepository departmentRepository,
                            AuthorizationService authorizationService,
                            TenantAdministrationAccessService access,
                            TenantRoleProvisioner roleProvisioner,
                            AuditService auditService,
                            RefreshTokenService refreshTokenService,
                            EmailChangeService emailChangeService) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.userBranchRepository = userBranchRepository;
        this.userDepartmentRepository = userDepartmentRepository;
        this.branchRepository = branchRepository;
        this.departmentRepository = departmentRepository;
        this.authorizationService = authorizationService;
        this.access = access;
        this.roleProvisioner = roleProvisioner;
        this.auditService = auditService;
        this.refreshTokenService = refreshTokenService;
        this.emailChangeService = emailChangeService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(UUID organizationId, String status, UUID branchId,
                                           String roleCode, int page, int size) {
        access.permission("USER_VIEW");
        UUID scopedOrganizationId = access.currentOrganizationOrAll();
        if (scopedOrganizationId != null) {
            organizationId = scopedOrganizationId;
        } else if (organizationId != null) {
            access.requireOrganization(organizationId);
        }
        Pageable pageable = PageRequests.of(page, size,
            Sort.by(Sort.Direction.ASC, "firstName")
                .and(Sort.by(Sort.Direction.ASC, "lastName")));
        boolean hasStatus = status != null && !status.isBlank();
        String normalizedRoleCode = roleCode == null || roleCode.isBlank() ? null : roleCode.trim();

        // Hospital administrators only ever see accounts within their assigned branches.
        if (isHospitalAdministrator()) {
            if (organizationId == null) {
                organizationId = authorizationService.requireOrganizationId();
            }
            Set<UUID> scopedBranches = callerBranchIds();
            if (scopedBranches.isEmpty()) {
                return PageResponse.from(Page.empty(pageable), this::toResponse);
            }
            if (branchId != null && !scopedBranches.contains(branchId)) {
                throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
            }
            if (branchId != null) {
                scopedBranches = Set.of(branchId);
            }
            Page<User> results = hasStatus
                    ? userRepository.findBranchScopedByStatus(organizationId, scopedBranches, status, pageable)
                    : userRepository.findBranchScoped(organizationId, scopedBranches, pageable);
            return PageResponse.from(results, this::toResponse);
        }

        if (normalizedRoleCode != null) {
            if (organizationId == null) {
                throw new BusinessValidationException("USER_ROLE_FILTER_REQUIRED",
                        "An organization is required when filtering users by role");
            }
            return PageResponse.from(
                    userRepository.findByOrganizationIdAndRoleCode(organizationId, normalizedRoleCode, pageable),
                    this::toResponse);
        }

        Page<User> results;
        if (organizationId != null && hasStatus) {
            results = userRepository.findByOrganizationIdAndStatus(organizationId, status, pageable);
        } else if (organizationId != null) {
            results = userRepository.findByOrganizationId(organizationId, pageable);
        } else if (hasStatus) {
            results = userRepository.findByStatus(status, pageable);
        } else {
            results = userRepository.findAll(pageable);
        }
        return PageResponse.from(results, this::toResponse);
    }

    @Transactional(readOnly = true)
    public UserResponse get(UUID userId) {
        access.permission("USER_VIEW");
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        enforceTargetUserBranchScope(user);
        return toResponse(user);
    }

    @Transactional
    public UserResponse create(UserCreateRequest request) {
        access.permission("USER_CREATE");
        UUID organizationId = request.organizationId() != null
                ? request.organizationId()
                : authorizationService.requireOrganizationId();
        access.requireOrganization(organizationId);

        UUID branchId = resolveTargetBranch(organizationId, request.branchId());
        String roleCode = resolveStaffRoleCode(request.roleCode());

        User user = userService.createUser(
                organizationId,
                request.firstName(),
                request.middleName(),
                request.lastName(),
                request.email(),
                request.phone(),
                request.employeeCode(),
                request.status(),
                request.password(),
                Boolean.TRUE.equals(request.mustChangePassword()));
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_CREATE", "User", user.getId()));

        if (roleCode != null) {
            Role role = roleProvisioner.ensureRole(organizationId, roleCode);
            roleProvisioner.ensureRoleAssignment(user.getId(), organizationId, role.getId(), null,
                    authorizationService.currentUserId());
            auditService.record(AuditService.AuditEntry.of(MODULE, "USER_ROLE_ASSIGN", "User", user.getId()));
        }
        if (branchId != null) {
            roleProvisioner.ensureBranchAssignment(user.getId(), organizationId, branchId,
                    authorizationService.currentUserId());
            auditService.record(AuditService.AuditEntry.of(MODULE, "USER_BRANCH_ASSIGN", "User", user.getId()));
        }
        return toResponse(user);
    }

    /**
     * Resolves and authorizes the branch a newly created account is assigned to. Hospital
     * administrators must target a branch within their own scope; owners and platform
     * administrators may target any branch belonging to the organization.
     */
    private UUID resolveTargetBranch(UUID organizationId, UUID requestedBranchId) {
        if (isHospitalAdministrator()) {
            Set<UUID> scopedBranches = callerBranchIds();
            UUID branchId = requestedBranchId != null ? requestedBranchId
                    : authorizationService.currentUser().branch().orElse(null);
            if (branchId == null) {
                throw new BusinessValidationException("USER_BRANCH_REQUIRED",
                        "A branch is required when creating a staff account");
            }
            if (!scopedBranches.contains(branchId)) {
                throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
            }
            requireBranchInOrganization(organizationId, branchId);
            return branchId;
        }
        if (requestedBranchId != null) {
            requireBranchInOrganization(organizationId, requestedBranchId);
        }
        return requestedBranchId;
    }

    private String resolveStaffRoleCode(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            return null;
        }
        String normalized = roleCode.trim();
        if (TenantRoleProvisioner.PRIVILEGED_ROLE_CODES.contains(normalized)) {
            throw new AuthorizationException("ROLE_ASSIGN_FORBIDDEN",
                    "Privileged roles cannot be assigned through staff creation");
        }
        if (!TenantRoleProvisioner.isStaffRole(normalized)) {
            throw new BusinessValidationException("STAFF_ROLE_INVALID",
                    "Unsupported staff role: " + normalized);
        }
        return normalized;
    }

    private void requireBranchInOrganization(UUID organizationId, UUID branchId) {
        branchRepository.findByIdAndOrganizationId(branchId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND",
                        "Branch not found for this organization"));
    }

    @Transactional
    public UserResponse update(UUID userId, UserUpdateRequest request) {
        access.permission("USER_UPDATE");
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        enforceTargetUserBranchScope(user);
        String normalizedEmail = UserService.normalizeEmail(request.email());
        if (!normalizedEmail.equalsIgnoreCase(user.getEmail())) {
            emailChangeService.requestForAdmin(userId, user.getOrganizationId(),
                    authorizationService.currentUser().branch().orElse(null),
                    authorizationService.currentUserId(), normalizedEmail, "USER_ADMIN");
        }
        user.setFirstName(request.firstName());
        user.setMiddleName(request.middleName());
        user.setLastName(request.lastName());
        user.setPhone(request.phone());
        user.setEmployeeCode(request.employeeCode());
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_UPDATE", "User", saved.getId()));
        return toResponse(saved);
    }

    @Transactional
    public UserResponse changeStatus(UUID userId, UserStatusRequest request) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
        access.requireOrganization(user.getOrganizationId());
        enforceTargetUserBranchScope(user);
        String status = request.status() == null ? null : request.status().trim().toUpperCase(Locale.ROOT);
        if (!STATUS_ACTIVE.equals(status) && !STATUS_INACTIVE.equals(status)) {
            throw new BusinessValidationException("USER_STATUS_INVALID", "Status must be ACTIVE or INACTIVE");
        }
        access.permission(STATUS_INACTIVE.equals(status) ? "USER_DISABLE" : "USER_UPDATE");
        user.setStatus(status);
        if (STATUS_INACTIVE.equals(status)) {
            refreshTokenService.revokeAllHospitalCanonical(userId);
            userService.revokeAccessTokens(userId);
        }
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_STATUS_CHANGE", "User", saved.getId()));
        return toResponse(saved);
    }

    @Transactional
    public void resetPassword(UUID userId, ResetPasswordRequest request) {
        access.permission("USER_UPDATE");
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
        access.requireOrganization(user.getOrganizationId());
        enforceTargetUserBranchScope(user);
        userService.setPassword(userId, request.newPassword(), Boolean.TRUE.equals(request.mustChangePassword()));
        refreshTokenService.revokeAllHospitalCanonical(userId);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_PASSWORD_RESET", "User", user.getId()));
    }

    @Transactional
    public UserResponse unlockAccount(UUID userId) {
        access.permission("USER_UPDATE");
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        enforceTargetUserBranchScope(user);
        userService.unlockAccount(userId);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_ACCOUNT_UNLOCKED", "User", user.getId()));
        return toResponse(user);
    }

    @Transactional
    public UserResponse assignBranch(UUID userId, UUID branchId) {
        access.permission("USER_UPDATE");
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        enforceTargetUserBranchScope(user);
        if (!branchRepository.existsById(branchId)) {
            throw new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found");
        }
        requireBranchInCallerScope(branchId);
        if (userBranchRepository.existsByUserIdAndBranchIdAndStatus(userId, branchId, STATUS_ACTIVE)) {
            throw new ConflictException("USER_BRANCH_EXISTS", "User is already assigned to this branch");
        }
        UserBranch assignment = new UserBranch();
        assignment.setUserId(userId);
        assignment.setOrganizationId(user.getOrganizationId());
        assignment.setBranchId(branchId);
        assignment.setStatus(STATUS_ACTIVE);
        assignment.setAssignedAt(Instant.now());
        assignment.setAssignedBy(authorizationService.currentUserId());
        UserBranch saved = userBranchRepository.save(assignment);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_BRANCH_ASSIGN", "UserBranch", saved.getId()));
        return toResponse(user);
    }

    @Transactional
    public UserResponse removeBranch(UUID userId, UUID branchId) {
        access.permission("USER_UPDATE");
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        enforceTargetUserBranchScope(user);
        requireBranchInCallerScope(branchId);
        UserBranch assignment = userBranchRepository.findFirstByUserIdAndBranchId(userId, branchId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_BRANCH_NOT_FOUND",
                        "User is not assigned to this branch"));
        userBranchRepository.delete(assignment);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_BRANCH_REMOVE", "UserBranch", assignment.getId()));
        return toResponse(user);
    }

    @Transactional
    public UserResponse assignDepartment(UUID userId, UUID departmentId) {
        access.permission("USER_UPDATE");
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        enforceTargetUserBranchScope(user);
        if (!departmentRepository.existsById(departmentId)) {
            throw new ResourceNotFoundException("DEPARTMENT_NOT_FOUND", "Department not found");
        }
        if (userDepartmentRepository.existsByUserIdAndDepartmentIdAndStatus(userId, departmentId, STATUS_ACTIVE)) {
            throw new ConflictException("USER_DEPARTMENT_EXISTS", "User is already assigned to this department");
        }
        UserDepartment assignment = new UserDepartment();
        assignment.setUserId(userId);
        assignment.setDepartmentId(departmentId);
        assignment.setStatus(STATUS_ACTIVE);
        assignment.setAssignedAt(Instant.now());
        UserDepartment saved = userDepartmentRepository.save(assignment);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_DEPARTMENT_ASSIGN", "UserDepartment", saved.getId()));
        return toResponse(user);
    }

    @Transactional
    public UserResponse removeDepartment(UUID userId, UUID departmentId) {
        access.permission("USER_UPDATE");
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        enforceTargetUserBranchScope(user);
        UserDepartment assignment = userDepartmentRepository.findFirstByUserIdAndDepartmentId(userId, departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_DEPARTMENT_NOT_FOUND",
                        "User is not assigned to this department"));
        userDepartmentRepository.delete(assignment);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_DEPARTMENT_REMOVE", "UserDepartment",
                assignment.getId()));
        return toResponse(user);
    }

    private UserResponse toResponse(User user) {
        return UserMapper.toResponse(user, resolveRoles(user.getId()), resolveBranches(user.getId()));
    }

    private List<UserRoleSummary> resolveRoles(UUID userId) {
        List<UserRole> assignments = userRoleRepository.findByUserIdAndStatus(userId, STATUS_ACTIVE);
        if (assignments.isEmpty()) {
            return List.of();
        }
        Set<UUID> roleIds = new LinkedHashSet<>();
        assignments.forEach(assignment -> roleIds.add(assignment.getRoleId()));
        return roleRepository.findByIdIn(roleIds).stream()
                .map(this::toRoleSummary)
                .sorted(Comparator.comparing(value -> value.code(),
                        Comparator.nullsLast((left, right) -> left.compareTo(right))))
                .toList();
    }

    private List<UserBranchSummary> resolveBranches(UUID userId) {
        List<UserBranch> assignments = userBranchRepository.findByUserIdAndStatus(userId, STATUS_ACTIVE);
        if (assignments.isEmpty()) {
            return List.of();
        }
        Set<UUID> branchIds = new LinkedHashSet<>();
        assignments.forEach(assignment -> branchIds.add(assignment.getBranchId()));
        return new ArrayList<>(branchRepository.findAllById(branchIds)).stream()
                .map(branch -> new UserBranchSummary(branch.getId(), branch.getCode(), branch.getName()))
                .sorted(Comparator.comparing(value -> value.name(),
                        Comparator.nullsLast((left, right) -> left.compareTo(right))))
                .toList();
    }

    private UserRoleSummary toRoleSummary(Role role) {
        return new UserRoleSummary(role.getId(), role.getCode(), role.getName());
    }

    /** True when the caller is a branch-scoped hospital administrator (and not an owner/platform admin). */
    private boolean isHospitalAdministrator() {
        return authorizationService.hasRole("HOSPITAL_ADMIN")
                && !authorizationService.hasRole("HOSPITAL_OWNER")
                && !authorizationService.hasRole("SUPER_ADMIN");
    }

    private Set<UUID> callerBranchIds() {
        return userBranchRepository
                .findByUserIdAndStatus(authorizationService.currentUserId(), STATUS_ACTIVE)
                .stream().map(userBranch -> userBranch.getBranchId()).collect(java.util.stream.Collectors.toSet());
    }

    private void requireBranchInCallerScope(UUID branchId) {
        if (isHospitalAdministrator() && !callerBranchIds().contains(branchId)) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        }
    }

    /**
     * Hospital administrators may only read/modify accounts that share at least one of their
     * assigned branches. Owners and platform administrators are not branch-restricted.
     */
    private void enforceTargetUserBranchScope(User user) {
        if (!isHospitalAdministrator()) {
            return;
        }
        Set<UUID> scopedBranches = callerBranchIds();
        if (scopedBranches.isEmpty()) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        }
        boolean inScope = userBranchRepository.findByUserIdAndStatus(user.getId(), STATUS_ACTIVE)
                .stream().anyMatch(assignment -> scopedBranches.contains(assignment.getBranchId()));
        if (!inScope) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        }
    }

    private User require(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() ->
                new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
    }
}
