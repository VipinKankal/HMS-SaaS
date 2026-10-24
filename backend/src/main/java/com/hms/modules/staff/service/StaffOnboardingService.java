package com.hms.modules.staff.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.master.repository.DepartmentRepository;
import com.hms.modules.doctor.entity.DoctorProfile;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.service.TenantRoleProvisioner;
import com.hms.modules.staff.dto.request.StaffOnboardRequest;
import com.hms.modules.staff.dto.response.StaffOnboardResponse;
import com.hms.modules.staff.entity.StaffInvitation;
import com.hms.modules.staff.entity.StaffOnboardingChecklist;
import com.hms.modules.staff.repository.ShiftDefinitionRepository;
import com.hms.modules.staff.repository.StaffInvitationRepository;
import com.hms.modules.staff.repository.StaffOnboardingChecklistRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserDepartment;
import com.hms.modules.user.repository.UserDepartmentRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserService;

/**
 * Smart, transactional staff onboarding. Creates the staff profile and login identity in
 * {@code PENDING_ACTIVATION} state, provisions the approved staff role, branch and department, opens
 * the onboarding checklist and issues a single-use invitation. Invitation delivery is transactional
 * through the notification pipeline, so a delivery failure never leaves a half-created staff record.
 */
@Service
public class StaffOnboardingService {

    private static final String AUDIT_MODULE = "STAFF";
    private static final String ENTITY_TYPE = "User";
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final StaffScopeService scope;
    private final UserService userService;
    private final UserRepository userRepository;
    private final UserDepartmentRepository userDepartmentRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final TenantRoleProvisioner roleProvisioner;
    private final StaffInvitationService invitationService;
    private final StaffInvitationRepository invitationRepository;
    private final StaffOnboardingChecklistRepository checklistRepository;
    private final DepartmentRepository departmentRepository;
    private final ShiftDefinitionRepository shiftDefinitionRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final StaffProfessionalDetailsService professionalDetailsService;
    private final StaffShiftService shiftService;

    public StaffOnboardingService(StaffScopeService scope,
                                  UserService userService,
                                  UserRepository userRepository,
                                  UserDepartmentRepository userDepartmentRepository,
                                  DoctorProfileRepository doctorProfileRepository,
                                  TenantRoleProvisioner roleProvisioner,
                                  StaffInvitationService invitationService,
                                  StaffInvitationRepository invitationRepository,
                                  StaffOnboardingChecklistRepository checklistRepository,
                                  DepartmentRepository departmentRepository,
                                  ShiftDefinitionRepository shiftDefinitionRepository,
                                  AuthorizationService authorizationService,
                                  AuditService auditService,
                                  StaffProfessionalDetailsService professionalDetailsService,
                                  StaffShiftService shiftService) {
        this.scope = scope;
        this.userService = userService;
        this.userRepository = userRepository;
        this.userDepartmentRepository = userDepartmentRepository;
        this.doctorProfileRepository = doctorProfileRepository;
        this.roleProvisioner = roleProvisioner;
        this.invitationService = invitationService;
        this.invitationRepository = invitationRepository;
        this.checklistRepository = checklistRepository;
        this.departmentRepository = departmentRepository;
        this.shiftDefinitionRepository = shiftDefinitionRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.professionalDetailsService = professionalDetailsService;
        this.shiftService = shiftService;
    }

    @Transactional
    public StaffOnboardResponse onboard(StaffOnboardRequest request) {
        if (!authorizationService.hasRole("HOSPITAL_ADMIN")
                && !authorizationService.hasRole("SUPER_ADMIN")) {
            throw new AuthorizationException("STAFF_ONBOARDING_FORBIDDEN",
                    "Only Hospital Admins can onboard staff");
        }
        authorizationService.requirePermission("USER_CREATE");
        UUID organizationId = scope.organizationId();
        UUID branchId = resolveBranch(request.branchId());

        String roleCode = resolveStaffRoleCode(request.roleCode());
        professionalDetailsService.validate(roleCode, request.professionalDetails());
        if (request.professionalDetails() != null && (request.phone() == null
                || !request.phone().trim().matches("\\+[1-9][0-9]{6,14}"))) {
            throw new BusinessValidationException("STAFF_PHONE_INVALID", "Mobile number must include an international country code");
        }
        UUID departmentId = resolveDepartment(organizationId, branchId, roleCode, request.departmentId());
        String doctorLevel = resolveDoctorLevel(roleCode, request.doctorLevel());
        validateShift(branchId, request.shiftDefinitionId());
        StaffOnboardResponse replay = professionalDetailsService.replay(organizationId, request);
        if (replay != null) return replay;

        if (request.employeeCode() != null && !request.employeeCode().isBlank()
                && userRepository.existsByOrganizationIdAndEmployeeCodeIgnoreCase(
                        organizationId, request.employeeCode().trim())) {
            throw new ConflictException("EMPLOYEE_CODE_EXISTS",
                    "This employee code is already in use in this organization");
        }

        String email = UserService.normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCaseAndOrganizationId(email, organizationId)) {
            throw new ConflictException("USER_EMAIL_EXISTS",
                    "A user with this email already exists in this hospital");
        }
        if (invitationRepository.existsByOrganizationIdAndEmailAndStatus(organizationId, email,
                StaffInvitation.STATUS_PENDING)
                || invitationRepository.existsByOrganizationIdAndEmailAndStatus(organizationId, email,
                StaffInvitation.STATUS_SENT)) {
            throw new ConflictException("INVITATION_ALREADY_PENDING",
                    "A pending invitation already exists for this email");
        }

        User staff = userService.createPendingStaffUser(
                organizationId,
                request.firstName().trim(),
                request.middleName() == null ? null : request.middleName().trim(),
                request.lastName().trim(),
                email,
                request.phone() == null ? null : request.phone().trim(),
                request.employeeCode() == null || request.employeeCode().isBlank()
                        ? "EMP-" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT)
                        : request.employeeCode().trim());

        Role role = roleProvisioner.ensureRole(organizationId, roleCode);
        roleProvisioner.ensureRoleAssignment(staff.getId(), organizationId, role.getId(), branchId,
                authorizationService.currentUserId());
        roleProvisioner.ensureBranchAssignment(staff.getId(), organizationId, branchId,
                authorizationService.currentUserId());
        if (departmentId != null) {
            assignDepartment(staff.getId(), departmentId);
        }
        if ("DOCTOR".equals(roleCode)) {
            ensureDoctorProfile(staff.getId(), request.professionalDetails());
        }
        // Flush the authoritative identity before inserting its profile extension through JDBC.
        userRepository.flush();
        professionalDetailsService.save(staff.getId(), organizationId, branchId, roleCode, request.professionalDetails());
        if (request.shiftDefinitionId() != null) {
            java.time.LocalDate shiftDate = request.professionalDetails() != null
                    && request.professionalDetails().joiningDate() != null
                    ? request.professionalDetails().joiningDate() : java.time.LocalDate.now();
            shiftService.assign(branchId, new com.hms.modules.staff.dto.request.StaffShiftAssignRequest(
                    staff.getId(), request.shiftDefinitionId(), shiftDate, "Initial staff assignment"));
        }
        ensureChecklist(organizationId, branchId, staff.getId());

        StaffInvitation invitation = invitationService.issue(
                organizationId, branchId, staff.getId(), email, roleCode, departmentId, doctorLevel,
                !Boolean.FALSE.equals(request.sendInvitation()));

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "STAFF_ONBOARDED", ENTITY_TYPE, staff.getId())
                .withOrganization(organizationId));

        StaffOnboardResponse response = new StaffOnboardResponse(
                staff.getId(), organizationId, branchId, email, roleCode,
                staff.getStatus(), staff.getAccountStatus(),
                invitation.getId(), invitation.getStatus(), invitation.getExpiresAt());
        professionalDetailsService.remember(organizationId, request, response);
        return response;
    }

    private UUID resolveBranch(UUID requestedBranchId) {
        Set<UUID> scoped = scope.scopedBranchIds();
        if (scoped.isEmpty()) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
        }
        if (requestedBranchId != null) {
            if (!scoped.contains(requestedBranchId)) {
                throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
            }
            return requestedBranchId;
        }
        UUID contextBranch = authorizationService.currentUser().branch().orElse(null);
        if (contextBranch != null && scoped.contains(contextBranch)) {
            return contextBranch;
        }
        return scoped.iterator().next();
    }

    private String resolveStaffRoleCode(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            throw new BusinessValidationException("STAFF_ROLE_REQUIRED", "A staff role is required");
        }
        String normalized = roleCode.trim().toUpperCase(Locale.ROOT);
        if (TenantRoleProvisioner.PRIVILEGED_ROLE_CODES.contains(normalized)) {
            throw new AuthorizationException("ROLE_ASSIGN_FORBIDDEN",
                    "Privileged roles cannot be assigned through staff onboarding");
        }
        if (!TenantRoleProvisioner.isStaffRole(normalized)) {
            throw new BusinessValidationException("STAFF_ROLE_INVALID",
                    "Unsupported staff role: " + normalized);
        }
        return normalized;
    }

    private UUID resolveDepartment(UUID organizationId, UUID branchId, String roleCode, UUID departmentId) {
        if (departmentId == null) {
            return null;
        }
        if (!departmentRepository.existsByIdAndOrganizationIdAndBranchId(departmentId, organizationId, branchId)) {
            throw new ResourceNotFoundException("DEPARTMENT_NOT_FOUND",
                    "Department not found for this branch");
        }
        return departmentId;
    }

    private String resolveDoctorLevel(String roleCode, String doctorLevel) {
        if (doctorLevel == null || doctorLevel.isBlank()) {
            return null;
        }
        if (!"DOCTOR".equals(roleCode)) {
            throw new BusinessValidationException("STAFF_DOCTOR_LEVEL_DOCTOR_ONLY",
                    "A doctor level can be assigned only when onboarding a doctor");
        }
        return doctorLevel.trim();
    }

    private void validateShift(UUID branchId, UUID shiftDefinitionId) {
        if (shiftDefinitionId != null
                && shiftDefinitionRepository.findByIdAndBranchId(shiftDefinitionId, branchId).isEmpty()) {
            throw new ResourceNotFoundException("SHIFT_NOT_FOUND", "Shift definition not found for this branch");
        }
    }

    private void assignDepartment(UUID userId, UUID departmentId) {
        if (userDepartmentRepository.existsByUserIdAndDepartmentIdAndStatus(userId, departmentId, STATUS_ACTIVE)) {
            return;
        }
        UserDepartment assignment = new UserDepartment();
        assignment.setUserId(userId);
        assignment.setDepartmentId(departmentId);
        assignment.setStatus(STATUS_ACTIVE);
        assignment.setAssignedAt(Instant.now());
        userDepartmentRepository.save(assignment);
    }

    private void ensureDoctorProfile(UUID userId, com.hms.modules.staff.dto.request.StaffProfessionalDetailsRequest details) {
        if (doctorProfileRepository.existsByUserId(userId)) {
            return;
        }
        Instant now = Instant.now();
        DoctorProfile profile = new DoctorProfile();
        profile.setUserId(userId);
        if (details != null) {
            profile.setMedicalRegistrationNumber(details.registrationNumber());
            profile.setQualification(details.qualification().trim());
            profile.setSpecialization(details.specialization());
            profile.setExperienceYears(details.experienceYears());
        }
        profile.setStatus(STATUS_ACTIVE);
        profile.setCreatedAt(now);
        profile.setUpdatedAt(now);
        doctorProfileRepository.save(profile);
    }

    private void ensureChecklist(UUID organizationId, UUID branchId, UUID userId) {
        if (checklistRepository.findByUserId(userId).isPresent()) {
            return;
        }
        Instant now = Instant.now();
        StaffOnboardingChecklist checklist = new StaffOnboardingChecklist();
        checklist.setOrganizationId(organizationId);
        checklist.setBranchId(branchId);
        checklist.setUserId(userId);
        checklist.setProfileCreated(true);
        checklist.setRoleAssigned(true);
        checklist.setInvitationAccepted(false);
        checklist.setAccountActivated(false);
        checklist.setDocumentsVerified(false);
        checklist.setOrientationCompleted(false);
        checklist.setCreatedAt(now);
        checklist.setUpdatedAt(now);
        checklistRepository.save(checklist);
    }
}
