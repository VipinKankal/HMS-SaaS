package com.hms.modules.staff.service;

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
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.auth.service.EmailChangeService;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.master.repository.DepartmentRepository;
import com.hms.security.rbac.entity.UserRole;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.modules.staff.dto.request.StaffProfileUpdateRequest;
import com.hms.modules.staff.dto.response.StaffProfileResponse;
import com.hms.modules.staff.dto.response.StaffSummaryResponse;
import com.hms.modules.staff.entity.StaffDocumentMetadata;
import com.hms.modules.staff.entity.StaffInvitation;
import com.hms.modules.staff.repository.StaffDocumentMetadataRepository;
import com.hms.modules.staff.repository.StaffInvitationRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserBranch;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.entity.UserDepartment;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserDepartmentRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserService;

/**
 * Branch-scoped staff directory and 360° staff profile. Every read is tenant-scoped; a hospital
 * administrator only ever sees accounts that share one of their assigned branches, and login and
 * employment states are reported separately.
 */
@Service
public class StaffDirectoryService {

    private static final String STATUS_ACTIVE = "ACTIVE";

    private final StaffScopeService scope;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserBranchRepository userBranchRepository;
    private final UserDepartmentRepository userDepartmentRepository;
    private final RoleRepository roleRepository;
    private final BranchRepository branchRepository;
    private final DepartmentRepository departmentRepository;
    private final StaffDocumentMetadataRepository documentRepository;
    private final StaffInvitationRepository invitationRepository;
    private final UserCredentialRepository credentialRepository;
    private final StaffChecklistService checklistService;
    private final StaffTargetGuard guard;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final StaffProfessionalDetailsService professionalDetailsService;
    private final StaffInvitationService invitationService;
    private final StaffAccessService accessService;
    private final EmailChangeService emailChangeService;

    public StaffDirectoryService(StaffScopeService scope,
                                 UserRepository userRepository,
                                 UserRoleRepository userRoleRepository,
                                 UserBranchRepository userBranchRepository,
                                 UserDepartmentRepository userDepartmentRepository,
                                 RoleRepository roleRepository,
                                 BranchRepository branchRepository,
                                 DepartmentRepository departmentRepository,
                                 StaffDocumentMetadataRepository documentRepository,
                                 StaffInvitationRepository invitationRepository,
                                 UserCredentialRepository credentialRepository,
                                 StaffChecklistService checklistService,
                                 StaffTargetGuard guard,
                                 AuthorizationService authorizationService,
                                 AuditService auditService,
                                 StaffProfessionalDetailsService professionalDetailsService,
                                 StaffInvitationService invitationService,
                                 StaffAccessService accessService,
                                 EmailChangeService emailChangeService) {
        this.scope = scope;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.userBranchRepository = userBranchRepository;
        this.userDepartmentRepository = userDepartmentRepository;
        this.roleRepository = roleRepository;
        this.branchRepository = branchRepository;
        this.departmentRepository = departmentRepository;
        this.documentRepository = documentRepository;
        this.invitationRepository = invitationRepository;
        this.credentialRepository = credentialRepository;
        this.checklistService = checklistService;
        this.guard = guard;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.professionalDetailsService = professionalDetailsService;
        this.invitationService = invitationService;
        this.accessService = accessService;
        this.emailChangeService = emailChangeService;
    }

    private void requireStaffViewPermission() {
        if (!authorizationService.hasRole("HOSPITAL_OWNER")
                && !authorizationService.hasRole("HOSPITAL_ADMIN")
                && !authorizationService.hasRole("SUPER_ADMIN")) {
            authorizationService.requirePermission("USER_VIEW");
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<StaffSummaryResponse> list(UUID branchId, String status, String accountStatus,
                                                   String roleCode, UUID departmentId,
                                                   String query, int page, int size) {
        requireStaffViewPermission();
        UUID organizationId = scope.organizationId();
        Set<UUID> scopedBranches = scope.scopedBranchIds();
        if (scopedBranches.isEmpty()) {
            return PageResponse.of(List.of(), page, size, 0, 0);
        }
        if (branchId != null) {
            if (!scopedBranches.contains(branchId)) {
                throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
            }
            scopedBranches = Set.of(branchId);
        }
        String normalizedQuery = query == null || query.isBlank() ? null : query.trim();
        String likePattern = normalizedQuery == null ? "%"
                : "%" + normalizedQuery.toLowerCase(java.util.Locale.ROOT) + "%";
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "firstName")
            .and(Sort.by(Sort.Direction.ASC, "lastName")));
        Page<User> users = userRepository.searchBranchScoped(organizationId, scopedBranches,
                blankToNull(accountStatus), blankToNull(status), blankToNull(roleCode),
                departmentId, likePattern, pageable);
List<UUID> userIds = users.getContent().stream().map(user -> user.getId()).toList();
        Map<UUID, List<String>> roleCodes = resolveRoleCodes(userIds);
        Map<UUID, List<UUID>> branchIds = resolveBranchIds(userIds);
        return PageResponse.from(users, user -> toSummary(user, roleCodes, branchIds));
    }

    @Transactional(readOnly = true)
    public StaffProfileResponse getProfile(UUID staffId) {
        requireStaffViewPermission();
        User staff = scope.requireStaff(staffId);
        Instant now = Instant.now();
        UserCredential credential = credentialRepository.findByUserId(staffId).orElse(null);
        boolean locked = credential != null && credential.getLockedUntil() != null
                && credential.getLockedUntil().isAfter(now);
        String doctorLevel = invitationRepository
                .findFirstByUserIdAndRoleCodeIgnoreCaseOrderByCreatedAtDesc(staffId, "DOCTOR")
                .map(invitation -> invitation.getDoctorLevel())
                .filter(level -> level != null && !level.isBlank())
                .orElse(null);
        return new StaffProfileResponse(
                staff.getId(),
                staff.getOrganizationId(),
                staff.getEmployeeCode(),
                staff.getFirstName(),
                staff.getMiddleName(),
                staff.getLastName(),
                staff.getEmail(),
                emailChangeService.pendingEmail(staffId),
                staff.getPhone(),
                staff.getStatus(),
                staff.getAccountStatus(),
                locked,
                staff.getLastLoginAt(),
                doctorLevel,
                resolveRoles(staffId),
                resolveBranches(staffId),
                resolveDepartments(staffId),
                documentSummary(staffId),
                checklistService.summary(staff),
                staff.getCreatedAt(),
                staff.getUpdatedAt());
    }

    @Transactional
    public StaffProfileResponse updateProfile(UUID staffId, StaffProfileUpdateRequest request) {
        authorizationService.requirePermission("USER_UPDATE");
        User staff = scope.requireStaff(staffId);
        guard.requireNonPrivilegedTarget(staff);

        String email = UserService.normalizeEmail(request.email());
        String previousEmail = staff.getEmail();
        boolean emailChanged = !email.equalsIgnoreCase(previousEmail == null ? "" : previousEmail);
        if (!email.equalsIgnoreCase(staff.getEmail())
                && userRepository.existsByEmailIgnoreCaseAndOrganizationId(email, staff.getOrganizationId())) {
            throw new ConflictException("USER_EMAIL_EXISTS", "A user with this email already exists in this hospital");
        }
        if (request.employeeCode() != null && !request.employeeCode().isBlank()
                && !request.employeeCode().equalsIgnoreCase(staff.getEmployeeCode())) {
            throw new BusinessValidationException("STAFF_ID_IMMUTABLE",
                    "A generated staff ID cannot be changed");
        }
        String employmentStatus = resolveEmploymentStatus(request.employmentStatus());
        String previousEmploymentStatus = staff.getStatus();
        boolean employmentStatusChanged = employmentStatus != null
                && !employmentStatus.equalsIgnoreCase(previousEmploymentStatus == null ? "" : previousEmploymentStatus);
        if (employmentStatusChanged && (request.reason() == null || request.reason().isBlank())) {
            throw new BusinessValidationException("STAFF_STATUS_REASON_REQUIRED",
                    "A reason is required when changing employment status");
        }
        staff.setFirstName(request.firstName());
        staff.setMiddleName(request.middleName());
        staff.setLastName(request.lastName());
        boolean pendingActivation = "PENDING_ACTIVATION".equals(staff.getAccountStatus());
        if (emailChanged && pendingActivation) {
            staff.setEmail(email);
        } else if (emailChanged) {
            emailChangeService.requestForAdmin(staffId, staff.getOrganizationId(),
                    authorizationService.currentUser().branch().orElse(null),
                    authorizationService.currentUserId(), email, "STAFF_ADMIN");
        }
        staff.setPhone(request.phone());
        if (employmentStatus != null) {
            staff.setStatus(employmentStatus);
        }
        staff.setUpdatedAt(Instant.now());
        userRepository.save(staff);

        if (request.professionalDetails() != null) {
            professionalDetailsService.updateProfileDetails(staffId, request.professionalDetails());
            invitationRepository.findFirstByUserIdAndRoleCodeIgnoreCaseOrderByCreatedAtDesc(staffId, "DOCTOR")
                    .ifPresent(invitation -> {
                        invitation.setDoctorLevel(request.professionalDetails().doctorLevel());
                        invitationRepository.save(invitation);
                    });
        }

        if (employmentStatusChanged && "INACTIVE".equals(employmentStatus)
                && !StaffAccessService.STATUS_DISABLED.equals(staff.getAccountStatus())) {
            accessService.updateAccountStatus(staffId,
                    new com.hms.modules.staff.dto.request.StaffAccountStatusRequest("DISABLED", request.reason().trim()));
        } else if (employmentStatusChanged && STATUS_ACTIVE.equals(employmentStatus)
                && (StaffAccessService.STATUS_DISABLED.equals(staff.getAccountStatus())
                || StaffAccessService.STATUS_SUSPENDED.equals(staff.getAccountStatus()))
                && credentialRepository.findByUserId(staffId).isPresent()) {
            accessService.updateAccountStatus(staffId,
                    new com.hms.modules.staff.dto.request.StaffAccountStatusRequest("ACTIVE", request.reason().trim()));
        }

        if (emailChanged && pendingActivation) {
            invitationRepository.findFirstByUserIdAndStatus(staffId, StaffInvitation.STATUS_SENT)
                    .or(() -> invitationRepository.findFirstByUserIdAndStatus(staffId, StaffInvitation.STATUS_PENDING))
                    .ifPresent(invitation -> invitationService.resendForEmailChange(invitation.getId()));
        }

        if (request.departmentId() != null) {
            replaceDepartment(staff, request.departmentId());
        }
        AuditService.AuditEntry auditEntry = AuditService.AuditEntry.of("STAFF",
                employmentStatusChanged ? "STAFF_EMPLOYMENT_STATUS_CHANGED" : "STAFF_PROFILE_UPDATED",
                "User", staffId).withOrganization(staff.getOrganizationId());
        if (employmentStatusChanged) {
            auditEntry = auditEntry.withSnapshot(
                    java.util.Map.of("status", previousEmploymentStatus == null ? "" : previousEmploymentStatus),
                    java.util.Map.of("status", staff.getStatus(), "reason", request.reason().trim()));
        }
        auditService.record(auditEntry);
        return getProfile(staffId);
    }

    private void replaceDepartment(User staff, UUID departmentId) {
        UUID branchId = userBranchRepository.findByUserIdAndStatus(staff.getId(), STATUS_ACTIVE).stream()
.map(userBranch -> userBranch.getBranchId()).findFirst().orElse(null);
        if (branchId == null || !departmentRepository.existsByIdAndOrganizationIdAndBranchId(
                departmentId, staff.getOrganizationId(), branchId)) {
            throw new ResourceNotFoundException("DEPARTMENT_NOT_FOUND", "Department not found for this branch");
        }
        for (UserDepartment existing : userDepartmentRepository.findByUserIdAndStatus(staff.getId(), STATUS_ACTIVE)) {
            if (!departmentId.equals(existing.getDepartmentId())) {
                existing.setStatus("INACTIVE");
                userDepartmentRepository.save(existing);
            }
        }
        if (!userDepartmentRepository.existsByUserIdAndDepartmentIdAndStatus(
                staff.getId(), departmentId, STATUS_ACTIVE)) {
            UserDepartment assignment = new UserDepartment();
            assignment.setUserId(staff.getId());
            assignment.setDepartmentId(departmentId);
            assignment.setStatus(STATUS_ACTIVE);
            assignment.setAssignedAt(Instant.now());
            userDepartmentRepository.save(assignment);
        }
    }

    private static String resolveEmploymentStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalized = status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!STATUS_ACTIVE.equals(normalized) && !"INACTIVE".equals(normalized)) {
            throw new BusinessValidationException("EMPLOYMENT_STATUS_INVALID",
                    "Employment status must be ACTIVE or INACTIVE");
        }
        return normalized;
    }

    private StaffSummaryResponse toSummary(User user, Map<UUID, List<String>> roleCodes,
                                           Map<UUID, List<UUID>> branchIds) {
        Map<String, String> summary = professionalDetailsService.summary(user.getId());
        return new StaffSummaryResponse(
                user.getId(),
                user.getOrganizationId(),
                user.getEmployeeCode(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getPhone(),
                user.getStatus(),
                user.getAccountStatus(),
                roleCodes.getOrDefault(user.getId(), List.of()),
                branchIds.getOrDefault(user.getId(), List.of()),
                user.getCreatedAt(),
                user.getLastLoginAt(), summary.get("invitationStatus"), summary.get("credentialStatus"),
                summary.get("joiningDate"), summary.get("departmentNames"));
    }

    private Map<UUID, List<String>> resolveRoleCodes(List<UUID> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        List<UserRole> assignments = userRoleRepository.findByUserIdInAndStatus(userIds, STATUS_ACTIVE);
Set<UUID> roleIds = assignments.stream().map(userRole -> userRole.getRoleId()).collect(Collectors.toSet());
        Map<UUID, String> codeById = roleRepository.findByIdIn(roleIds).stream()
                .collect(Collectors.toMap(role -> role.getId(), role -> role.getCode()));
        Map<UUID, List<String>> result = new java.util.HashMap<>();
        for (UserRole assignment : assignments) {
            String code = codeById.get(assignment.getRoleId());
            if (code != null) {
                result.computeIfAbsent(assignment.getUserId(), key -> new ArrayList<>());
                if (!result.get(assignment.getUserId()).contains(code)) {
                    result.get(assignment.getUserId()).add(code);
                }
            }
        }
        return result;
    }

    private Map<UUID, List<UUID>> resolveBranchIds(List<UUID> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, List<UUID>> result = new java.util.HashMap<>();
        for (UserBranch assignment : userBranchRepository.findByUserIdInAndStatus(userIds, STATUS_ACTIVE)) {
            result.computeIfAbsent(assignment.getUserId(), key -> new ArrayList<>());
            if (!result.get(assignment.getUserId()).contains(assignment.getBranchId())) {
                result.get(assignment.getUserId()).add(assignment.getBranchId());
            }
        }
        return result;
    }

    private List<StaffProfileResponse.UserRoleView> resolveRoles(UUID userId) {
        List<UserRole> assignments = userRoleRepository.findByUserIdAndStatus(userId, STATUS_ACTIVE);
        if (assignments.isEmpty()) {
            return List.of();
        }
        Set<UUID> roleIds = new LinkedHashSet<>();
        assignments.forEach(assignment -> roleIds.add(assignment.getRoleId()));
        return roleRepository.findByIdIn(roleIds).stream()
                .map(role -> new StaffProfileResponse.UserRoleView(role.getId(), role.getCode(), role.getName()))
                .sorted(Comparator.comparing(role -> role.code(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private List<StaffProfileResponse.BranchView> resolveBranches(UUID userId) {
        List<UserBranch> assignments = userBranchRepository.findByUserIdAndStatus(userId, STATUS_ACTIVE);
        if (assignments.isEmpty()) {
            return List.of();
        }
        Set<UUID> branchIds = new LinkedHashSet<>();
        assignments.forEach(assignment -> branchIds.add(assignment.getBranchId()));
        return branchRepository.findAllById(branchIds).stream()
                .map(branch -> new StaffProfileResponse.BranchView(branch.getId(), branch.getCode(), branch.getName()))
                .sorted(Comparator.comparing(branch -> branch.name(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private List<StaffProfileResponse.DepartmentView> resolveDepartments(UUID userId) {
        List<UserDepartment> assignments = userDepartmentRepository.findByUserIdAndStatus(userId, STATUS_ACTIVE);
        if (assignments.isEmpty()) {
            return List.of();
        }
        Set<UUID> departmentIds = new LinkedHashSet<>();
        assignments.forEach(assignment -> departmentIds.add(assignment.getDepartmentId()));
        return departmentRepository.findAllById(departmentIds).stream()
                .map(department -> new StaffProfileResponse.DepartmentView(
                        department.getId(), department.getCode(), department.getName()))
                .sorted(Comparator.comparing(department -> department.name(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private StaffProfileResponse.DocumentSummary documentSummary(UUID staffId) {
        List<StaffDocumentMetadata> documents = documentRepository.findByUserIdOrderByCreatedAtDesc(staffId);
        long verified = documents.stream()
                .filter(doc -> StaffDocumentMetadata.VERIFICATION_VERIFIED.equals(doc.getVerificationStatus()))
                .count();
        long pending = documents.stream()
                .filter(doc -> StaffDocumentMetadata.VERIFICATION_UNVERIFIED.equals(doc.getVerificationStatus()))
                .count();
        long expired = documents.stream()
                .filter(doc -> StaffDocumentMetadata.VERIFICATION_EXPIRED.equals(doc.getVerificationStatus())
                        || (doc.getExpiresAt() != null && doc.getExpiresAt().isBefore(Instant.now())))
                .count();
        return new StaffProfileResponse.DocumentSummary(documents.size(), verified, pending, expired);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
