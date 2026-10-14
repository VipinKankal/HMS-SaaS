package com.hms.user.service;



import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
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

import com.hms.audit.service.AuditService;
import com.hms.user.dto.request.ResetPasswordRequest;
import com.hms.branch.repository.BranchRepository;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.common.security.AuthorizationService;
import com.hms.common.security.TenantAdministrationAccessService;
import com.hms.master.repository.DepartmentRepository;
import com.hms.rbac.entity.Role;
import com.hms.rbac.entity.UserRole;
import com.hms.rbac.repository.RoleRepository;
import com.hms.rbac.repository.UserRoleRepository;
import com.hms.user.dto.request.UserCreateRequest;
import com.hms.user.dto.request.UserStatusRequest;
import com.hms.user.dto.request.UserUpdateRequest;
import com.hms.user.dto.response.UserBranchSummary;
import com.hms.user.dto.response.UserResponse;
import com.hms.user.dto.response.UserRoleSummary;
import com.hms.user.entity.User;
import com.hms.user.entity.UserBranch;
import com.hms.user.entity.UserDepartment;
import com.hms.user.mapper.UserMapper;
import com.hms.user.repository.UserBranchRepository;
import com.hms.user.repository.UserDepartmentRepository;
import com.hms.user.repository.UserRepository;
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
    private final AuditService auditService;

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
                            AuditService auditService) {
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
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(UUID organizationId, String status, int page, int size) {
        access.permission("USER_VIEW");
        UUID scopedOrganizationId = access.currentOrganizationOrAll();
        if (scopedOrganizationId != null) {
            organizationId = scopedOrganizationId;
        } else if (organizationId != null) {
            access.requireOrganization(organizationId);
        }
        Pageable pageable = PageRequests.of(page, size,
                Sort.by(Sort.Direction.ASC, PropertyPaths.path(User::getFirstName))
                        .and(Sort.by(Sort.Direction.ASC, PropertyPaths.path(User::getLastName))));
        boolean hasStatus = status != null && !status.isBlank();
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
        return toResponse(user);
    }

    @Transactional
    public UserResponse create(UserCreateRequest request) {
        access.permission("USER_CREATE");
        UUID organizationId = request.organizationId() != null
                ? request.organizationId()
                : authorizationService.requireOrganizationId();
        access.requireOrganization(organizationId);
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
        return toResponse(user);
    }

    @Transactional
    public UserResponse update(UUID userId, UserUpdateRequest request) {
        access.permission("USER_UPDATE");
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        String normalizedEmail = UserService.normalizeEmail(request.email());
        if (!normalizedEmail.equalsIgnoreCase(user.getEmail())
                && userRepository.existsByEmailIgnoreCaseAndOrganizationId(
                        normalizedEmail, user.getOrganizationId())) {
            throw new ConflictException("USER_EMAIL_EXISTS", "A user with this email already exists");
        }
        user.setFirstName(request.firstName());
        user.setMiddleName(request.middleName());
        user.setLastName(request.lastName());
        user.setEmail(normalizedEmail);
        user.setPhone(request.phone());
        user.setEmployeeCode(request.employeeCode());
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_UPDATE", "User", saved.getId()));
        return toResponse(saved);
    }

    @Transactional
    public UserResponse changeStatus(UUID userId, UserStatusRequest request) {
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        String status = request.status() == null ? null : request.status().trim().toUpperCase(Locale.ROOT);
        if (!STATUS_ACTIVE.equals(status) && !STATUS_INACTIVE.equals(status)) {
            throw new BusinessValidationException("USER_STATUS_INVALID", "Status must be ACTIVE or INACTIVE");
        }
        access.permission(STATUS_INACTIVE.equals(status) ? "USER_DISABLE" : "USER_UPDATE");
        user.setStatus(status);
        if (STATUS_INACTIVE.equals(status)) userService.revokeAccessTokens(userId);
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_STATUS_CHANGE", "User", saved.getId()));
        return toResponse(saved);
    }

    @Transactional
    public void resetPassword(UUID userId, ResetPasswordRequest request) {
        access.permission("USER_UPDATE");
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        userService.setPassword(userId, request.newPassword(), Boolean.TRUE.equals(request.mustChangePassword()));
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_PASSWORD_RESET", "User", user.getId()));
    }

    @Transactional
    public UserResponse unlockAccount(UUID userId) {
        access.permission("USER_UPDATE");
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        userService.unlockAccount(userId);
        auditService.record(AuditService.AuditEntry.of(MODULE, "USER_ACCOUNT_UNLOCKED", "User", user.getId()));
        return toResponse(user);
    }

    @Transactional
    public UserResponse assignBranch(UUID userId, UUID branchId) {
        access.permission("USER_UPDATE");
        User user = require(userId);
        access.requireOrganization(user.getOrganizationId());
        if (!branchRepository.existsById(branchId)) {
            throw new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found");
        }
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

    private User require(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() ->
                new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
    }
}
