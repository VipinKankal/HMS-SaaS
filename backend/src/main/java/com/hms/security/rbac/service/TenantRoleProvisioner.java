package com.hms.security.rbac.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.hms.security.rbac.entity.Permission;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.entity.RolePermission;
import com.hms.security.rbac.entity.UserRole;
import com.hms.security.rbac.repository.PermissionRepository;
import com.hms.security.rbac.repository.RolePermissionRepository;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.modules.user.entity.UserBranch;
import com.hms.modules.user.repository.UserBranchRepository;

/**
 * Provisions the organization-scoped roles used by hospital staff onboarding
 * (FLOW-02).
 *
 * <p>
 * When a hospital owner or administrator is invited/accepted, or a staff
 * account is created,
 * the target role may not exist yet for that organization. This component
 * find-or-creates the
 * role (as an {@code ORGANIZATION}-scoped system role) and links a curated
 * permission set so the
 * new account immediately has a usable access context.
 * </p>
 *
 * <p>
 * Role provisioning deliberately bypasses
 * {@code RoleService}/{@code UserRoleService} so that
 * hospital owners/admins never need {@code ROLE_CREATE}/{@code ROLE_ASSIGN}
 * themselves. Platform roles
 * ({@code SUPER_ADMIN}, {@code HOSPITAL_OWNER}, {@code HOSPITAL_ADMIN}) are
 * never provisioned here.
 * </p>
 */
@Service
public class TenantRoleProvisioner {

    public static final String HOSPITAL_OWNER = "HOSPITAL_OWNER";
    public static final String HOSPITAL_ADMIN = "HOSPITAL_ADMIN";

    /** Staff roles a hospital owner/administrator may assign directly. */
    public static final Set<String> STAFF_ROLE_CODES = Set.of(
            "DOCTOR", "RECEPTIONIST", "LABORATORY_STAFF", "RADIOLOGY_STAFF");

    /** Roles that may only ever be assigned by a platform super administrator. */
    public static final Set<String> PRIVILEGED_ROLE_CODES = Set.of(
            "SUPER_ADMIN", HOSPITAL_OWNER, HOSPITAL_ADMIN);

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String SCOPE_ORGANIZATION = "ORGANIZATION";

    public record RoleDefinition(String name, String description, Set<String> permissionCodes) {
    }

    private static final Map<String, RoleDefinition> CATALOG = Map.ofEntries(
            Map.entry(HOSPITAL_OWNER, new RoleDefinition("Hospital Owner",
                    "Owns a hospital organization and manages its administrators and staff",
                    Set.of("ORGANIZATION_VIEW", "ORGANIZATION_UPDATE", "BRANCH_VIEW", "USER_VIEW", "USER_CREATE",
                            "USER_UPDATE", "USER_DISABLE", "REPORT_QUERY", "AUDIT_VIEW",
                            "HOSPITAL_ADMIN_DASHBOARD", "STAFF_AUDIT_VIEW",
                            "DOCUMENT_VIEW", "DOCUMENT_UPLOAD", "DOCUMENT_DOWNLOAD", "DOCUMENT_DELETE",
                            "PATIENT_VIEW", "PATIENT_CREATE", "PATIENT_UPDATE", "PATIENT_ARCHIVE",
                            "PATIENT_REFUND_VIEW",
                            "DEPARTMENT_CREATE", "DEPARTMENT_UPDATE", "DEPARTMENT_ARCHIVE"))),
            Map.entry(HOSPITAL_ADMIN, new RoleDefinition("Hospital Administrator",
                    "Administers a hospital branch and its staff accounts",
                    Set.of("ORGANIZATION_VIEW", "BRANCH_VIEW", "USER_VIEW", "USER_CREATE",
                            "USER_UPDATE", "USER_DISABLE", "REPORT_QUERY",
                            "HOSPITAL_ADMIN_DASHBOARD", "STAFF_AUDIT_VIEW", "IPD_BED_TRANSFER",
                            "DOCUMENT_VIEW", "DOCUMENT_UPLOAD", "DOCUMENT_DOWNLOAD", "DOCUMENT_DELETE",
                            "PATIENT_VIEW", "PATIENT_CREATE", "PATIENT_UPDATE", "PATIENT_ARCHIVE",
                            "DEPARTMENT_CREATE", "DEPARTMENT_UPDATE", "DEPARTMENT_ARCHIVE"))),
            Map.entry("DOCTOR", new RoleDefinition("Doctor", "Clinical practitioner",
                    Set.of("OPD_VIEW", "PATIENT_VIEW", "DEPARTMENT_VIEW",
                            "PATIENT_IDENTIFIER_VIEW", "PATIENT_VITAL_VIEW",
                            "PATIENT_VITAL_CREATE", "PATIENT_VITAL_UPDATE", "DOCTOR_VIEW",
                            "APPOINTMENT_VIEW", "CLINICAL_CONSULTATION_VIEW",
                            "CLINICAL_DIAGNOSIS_VIEW", "CLINICAL_PRESCRIPTION_VIEW",
                            "CONSULTATION_CREATE", "CONSULTATION_COMPLETE",
                            "LAB_ORDER_CREATE", "LAB_RESULT_VIEW", "RADIOLOGY_ORDER_CREATE",
                            "DOCTOR_CLINICAL_RECORD_VIEW", "IPD_MEDICAL_CLEARANCE_APPROVE",
                            "CLINICAL_NOTE_VIEW"))),
            Map.entry("RECEPTIONIST",
                    new RoleDefinition("Receptionist", "Front-desk registration, scheduling, and patient services",
                            Set.of("PATIENT_VIEW", "PATIENT_CREATE", "PATIENT_UPDATE", "DEPARTMENT_VIEW",
                                    "LAB_ORDER_VIEW", "LAB_REPORT_PRINT",
                                    "PATIENT_BILL_VIEW", "PATIENT_BILL_CREATE",
                                    "PATIENT_PAYMENT_VIEW", "PATIENT_PAYMENT_CREATE",
                                    "OPD_VIEW",
                                    "PATIENT_IDENTIFIER_VIEW", "PATIENT_IDENTIFIER_CREATE",
                                    "PATIENT_IDENTIFIER_UPDATE", "APPOINTMENT_VIEW", "APPOINTMENT_CREATE",
                                    "APPOINTMENT_UPDATE", "APPOINTMENT_CANCEL", "APPOINTMENT_CHECK_IN",
                                    "APPOINTMENT_AVAILABILITY_OVERRIDE",
                                    "PATIENT_REFUND_VIEW", "PATIENT_REFUND_EXECUTE",
                                    "DOCTOR_VIEW",
                                    "RECEP_ADMISSION_VIEW", "RECEP_BED_VIEW",
                                    "IPD_ADMISSION_CREATE", "IPD_BED_ASSIGN", "IPD_BED_TRANSFER", "IPD_DISCHARGE"))),
            Map.entry("LABORATORY_STAFF", new RoleDefinition("Laboratory Staff", "Laboratory operations",
                    Set.of("PATIENT_VIEW", "LAB_ORDER_VIEW", "LAB_ORDER_CREATE", "LAB_RESULT_VIEW",
                            "LAB_RESULT_ENTER", "LAB_RESULT_VERIFY", "LAB_RESULT_FINALIZE",
                            "LAB_RESULT_AMEND"))),
            Map.entry("RADIOLOGY_STAFF", new RoleDefinition("Radiology Staff", "Radiology operations",
                    Set.of("PATIENT_VIEW", "RADIOLOGY_ORDER_VIEW", "RADIOLOGY_REPORT_VIEW", "PACS_VIEW",
                            "PACS_STUDY_CREATE", "RADIOLOGY_REPORT_FINALIZE"))));

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserBranchRepository userBranchRepository;

    public TenantRoleProvisioner(RoleRepository roleRepository,
            PermissionRepository permissionRepository,
            RolePermissionRepository rolePermissionRepository,
            UserRoleRepository userRoleRepository,
            UserBranchRepository userBranchRepository) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.userRoleRepository = userRoleRepository;
        this.userBranchRepository = userBranchRepository;
    }

    public static boolean isKnownRole(String roleCode) {
        return roleCode != null && CATALOG.containsKey(roleCode);
    }

    public static boolean isStaffRole(String roleCode) {
        return roleCode != null && STAFF_ROLE_CODES.contains(roleCode);
    }

    public static Set<String> permissionCodesFor(String roleCode) {
        RoleDefinition definition = CATALOG.get(roleCode);
        return definition == null ? Set.of() : definition.permissionCodes();
    }

    /**
     * Returns the organization-scoped role for {@code roleCode}, creating it (with
     * its curated
     * permission links) on first use. Falls back to a pre-existing global role with
     * the same code.
     */
    @Transactional
    public Role ensureRole(UUID organizationId, String roleCode) {
        Optional<Role> existing = roleRepository.findFirstByOrganizationIdAndCode(organizationId, roleCode);
        if (existing.isPresent()) {
            Role role = existing.get();
            reconcileReceptionistBillingPermissions(role);
            reconcileReceptionistAppointmentOverride(role);
            reconcileReceptionistLabOrderViewPermission(role);
            reconcileLaboratoryWorkflowPermissions(role);
            reconcileRadiologyOperationsPermissions(role);
            reconcileOwnerOrganizationPermissions(role);
            reconcileDoctorPermissions(role);
            return role;
        }
        Optional<Role> global = roleRepository.findFirstByOrganizationIdIsNullAndCode(roleCode);
        if (global.isPresent()) {
            Role role = global.get();
            reconcileReceptionistBillingPermissions(role);
            reconcileReceptionistAppointmentOverride(role);
            reconcileReceptionistLabOrderViewPermission(role);
            reconcileLaboratoryWorkflowPermissions(role);
            reconcileRadiologyOperationsPermissions(role);
            reconcileOwnerOrganizationPermissions(role);
            reconcileDoctorPermissions(role);
            return role;
        }
        RoleDefinition definition = CATALOG.get(roleCode);
        if (definition == null) {
            throw new IllegalArgumentException("No role definition registered for " + roleCode);
        }
        Instant now = Instant.now();
        Role entity = new Role();
        entity.setOrganizationId(organizationId);
        entity.setCode(roleCode);
        entity.setName(definition.name());
        entity.setDescription(definition.description());
        entity.setScopeType(SCOPE_ORGANIZATION);
        entity.setSystemRole(true);
        entity.setStatus(STATUS_ACTIVE);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Role saved;
        try {
            saved = roleRepository.save(entity);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            Optional<Role> existingRole = roleRepository.findFirstByOrganizationIdAndCode(organizationId, roleCode);
            if (existingRole.isPresent()) {
                Role role = existingRole.get();
                reconcileReceptionistBillingPermissions(role);
                reconcileReceptionistAppointmentOverride(role);
                reconcileReceptionistLabOrderViewPermission(role);
                reconcileLaboratoryWorkflowPermissions(role);
                reconcileRadiologyOperationsPermissions(role);
                reconcileOwnerOrganizationPermissions(role);
                reconcileDoctorPermissions(role);
                return role;
            }
            throw new IllegalStateException("Role creation race condition: " + e.getMessage());
        }
        linkPermissions(saved, definition.permissionCodes(), now);
        return saved;
    }

    private void reconcileDoctorPermissions(Role role) {
        if (!"DOCTOR".equals(role.getCode()) || !STATUS_ACTIVE.equals(role.getStatus())) {
            return;
        }

        Set<UUID> existingPermissionIds = new LinkedHashSet<>();
        for (RolePermission rolePermission : rolePermissionRepository.findByRoleId(role.getId())) {
            existingPermissionIds.add(rolePermission.getPermissionId());
        }
        List<Permission> permissions = permissionRepository.findByCodeIn(Set.of(
                "OPD_VIEW", "CONSULTATION_CREATE", "CONSULTATION_COMPLETE",
                "LAB_ORDER_CREATE", "LAB_RESULT_VIEW", "RADIOLOGY_ORDER_CREATE",
                "DOCTOR_CLINICAL_RECORD_VIEW"));
        Instant now = Instant.now();
        List<RolePermission> links = new ArrayList<>();
        for (Permission permission : permissions) {
            if (!STATUS_ACTIVE.equals(permission.getStatus()) || existingPermissionIds.contains(permission.getId())) {
                continue;
            }
            RolePermission link = new RolePermission();
            link.setRoleId(role.getId());
            link.setPermissionId(permission.getId());
            link.setCreatedAt(now);
            links.add(link);
        }
        if (!links.isEmpty()) {
            rolePermissionRepository.saveAll(links);
        }
    }

    private void reconcileReceptionistLabOrderViewPermission(Role role) {
        if ("RECEPTIONIST".equals(role.getCode()) && STATUS_ACTIVE.equals(role.getStatus())) {
            reconcilePermissions(role, Set.of("LAB_ORDER_VIEW", "LAB_REPORT_PRINT"));
            removePermissions(role, Set.of("LAB_RESULT_VIEW"));
        }
    }

    private void reconcileLaboratoryWorkflowPermissions(Role role) {
        if ("LABORATORY_STAFF".equals(role.getCode()) && STATUS_ACTIVE.equals(role.getStatus())) {
            reconcilePermissions(role, Set.of(
                    "PATIENT_VIEW", "LAB_ORDER_VIEW", "LAB_ORDER_CREATE", "LAB_RESULT_VIEW",
                    "LAB_RESULT_ENTER", "LAB_RESULT_VERIFY", "LAB_RESULT_FINALIZE", "LAB_RESULT_AMEND"));
        }
    }

    private void reconcilePermissions(Role role, Set<String> permissionCodes) {
        Set<UUID> existingPermissionIds = rolePermissionRepository.findByRoleId(role.getId()).stream()
            .filter(java.util.Objects::nonNull)
                .map(link -> link.getPermissionId())
                .collect(java.util.stream.Collectors.toSet());
        List<RolePermission> links = permissionRepository.findByCodeIn(permissionCodes).stream()
                .filter(permission -> STATUS_ACTIVE.equals(permission.getStatus()))
                .filter(permission -> !existingPermissionIds.contains(permission.getId()))
                .map(permission -> {
                    RolePermission link = new RolePermission();
                    link.setRoleId(role.getId());
                    link.setPermissionId(permission.getId());
                    link.setCreatedAt(Instant.now());
                    return link;
                })
                .toList();
        if (!links.isEmpty()) {
            rolePermissionRepository.saveAll(links);
        }
    }

    private void removePermissions(Role role, Set<String> permissionCodes) {
        Set<UUID> permissionIds = permissionRepository.findByCodeIn(permissionCodes).stream()
                .filter(permission -> permission != null)
                .map(permission -> permission.getId())
                .collect(java.util.stream.Collectors.toSet());
        if (permissionIds.isEmpty()) {
            return;
        }
        List<RolePermission> links = rolePermissionRepository.findByRoleId(role.getId()).stream()
                .filter(link -> permissionIds.contains(link.getPermissionId()))
                .toList();
        if (!links.isEmpty()) {
            rolePermissionRepository.deleteAll(links);
        }
    }

    private void reconcileReceptionistBillingPermissions(Role role) {
        if (!"RECEPTIONIST".equals(role.getCode()) || !STATUS_ACTIVE.equals(role.getStatus())) {
            return;
        }
        Set<UUID> existingPermissionIds = new LinkedHashSet<>();
        for (RolePermission rolePermission : rolePermissionRepository.findByRoleId(role.getId())) {
            existingPermissionIds.add(rolePermission.getPermissionId());
        }
        List<Permission> obsoletePermissions = permissionRepository.findByCodeIn(Set.of(
                "PATIENT_REFUND_REQUEST",
                "PATIENT_REFUND_APPROVE",
                "PATIENT_REFUND_PROCESS",
                "PATIENT_REFUND_NON_CONSULTATION_REQUEST",
                "PATIENT_REFUND_NON_CONSULTATION_APPROVE",
                "PATIENT_REFUND_NON_CONSULTATION_PROCESS"));
        Set<UUID> obsoleteIds = obsoletePermissions.stream()
                .filter(java.util.Objects::nonNull)
                .map(permission -> permission.getId())
                .collect(java.util.stream.Collectors.toSet());
        rolePermissionRepository.findByRoleId(role.getId()).stream()
                .filter(link -> obsoleteIds.contains(link.getPermissionId()))
                .forEach(rolePermissionRepository::delete);
        List<Permission> permissions = permissionRepository.findByCodeIn(Set.of(
                "PATIENT_BILL_VIEW", "PATIENT_BILL_CREATE", "PATIENT_PAYMENT_CREATE",
                "PATIENT_REFUND_VIEW", "PATIENT_REFUND_EXECUTE", "OPD_VIEW",
                "IPD_DISCHARGE"));
        Instant now = Instant.now();
        List<RolePermission> links = new ArrayList<>();
        for (Permission permission : permissions) {
            if (!STATUS_ACTIVE.equals(permission.getStatus()) || existingPermissionIds.contains(permission.getId())) {
                continue;
            }
            RolePermission link = new RolePermission();
            link.setRoleId(role.getId());
            link.setPermissionId(permission.getId());
            link.setCreatedAt(now);
            links.add(link);
        }
        if (!links.isEmpty()) {
            rolePermissionRepository.saveAll(links);
        }
    }

    private void reconcileReceptionistAppointmentOverride(Role role) {
        if (!"RECEPTIONIST".equals(role.getCode()) || !STATUS_ACTIVE.equals(role.getStatus())) {
            return;
        }
        Set<UUID> existingPermissionIds = rolePermissionRepository.findByRoleId(role.getId()).stream()
                .filter(java.util.Objects::nonNull)
                .map(rolePermission -> rolePermission.getPermissionId())
                .collect(java.util.stream.Collectors.toSet());
        List<RolePermission> links = permissionRepository
                .findByCodeIn(Set.of("APPOINTMENT_AVAILABILITY_OVERRIDE")).stream()
                .filter(permission -> STATUS_ACTIVE.equals(permission.getStatus()))
                .filter(permission -> !existingPermissionIds.contains(permission.getId()))
                .map(permission -> {
                    RolePermission link = new RolePermission();
                    link.setRoleId(role.getId());
                    link.setPermissionId(permission.getId());
                    link.setCreatedAt(Instant.now());
                    return link;
                })
                .toList();
        if (!links.isEmpty()) {
            rolePermissionRepository.saveAll(links);
        }
    }

    private void reconcileRadiologyOperationsPermissions(Role role) {
        if (!"RADIOLOGY_STAFF".equals(role.getCode()) || !STATUS_ACTIVE.equals(role.getStatus())) {
            return;
        }
        Set<UUID> existingPermissionIds = rolePermissionRepository.findByRoleId(role.getId()).stream()
                .filter(java.util.Objects::nonNull)
                .map(rolePermission -> rolePermission.getPermissionId())
                .collect(java.util.stream.Collectors.toSet());
        List<RolePermission> links = permissionRepository.findByCodeIn(
                Set.of("PACS_STUDY_CREATE", "RADIOLOGY_REPORT_FINALIZE")).stream()
                .filter(permission -> STATUS_ACTIVE.equals(permission.getStatus()))
                .filter(permission -> !existingPermissionIds.contains(permission.getId()))
                .map(permission -> {
                    RolePermission link = new RolePermission();
                    link.setRoleId(role.getId());
                    link.setPermissionId(permission.getId());
                    link.setCreatedAt(Instant.now());
                    return link;
                })
                .toList();
        if (!links.isEmpty()) {
            rolePermissionRepository.saveAll(links);
        }
    }

    private void reconcileOwnerOrganizationPermissions(Role role) {
        if (!HOSPITAL_OWNER.equals(role.getCode()) || !STATUS_ACTIVE.equals(role.getStatus())) {
            return;
        }
        Set<UUID> existingPermissionIds = new LinkedHashSet<>();
        for (RolePermission rolePermission : rolePermissionRepository.findByRoleId(role.getId())) {
            existingPermissionIds.add(rolePermission.getPermissionId());
        }
        List<Permission> permissions = permissionRepository
                .findByCodeIn(Set.of("ORGANIZATION_VIEW", "ORGANIZATION_UPDATE"));
        Instant now = Instant.now();
        List<RolePermission> links = new ArrayList<>();
        for (Permission permission : permissions) {
            if (!STATUS_ACTIVE.equals(permission.getStatus()) || existingPermissionIds.contains(permission.getId())) {
                continue;
            }
            RolePermission link = new RolePermission();
            link.setRoleId(role.getId());
            link.setPermissionId(permission.getId());
            link.setCreatedAt(now);
            links.add(link);
        }
        if (!links.isEmpty()) {
            rolePermissionRepository.saveAll(links);
        }
    }

    /**
     * Ensures an active {@link UserRole} assignment exists for the user, returning
     * it.
     */
    @Transactional
    public UserRole ensureRoleAssignment(UUID userId, UUID organizationId, UUID roleId,
            UUID branchId, UUID assignedBy) {
        Optional<UserRole> existing = userRoleRepository.findFirstByUserIdAndRoleIdAndStatus(userId, roleId,
                STATUS_ACTIVE);
        if (existing.isPresent()) {
            return existing.get();
        }
        UserRole assignment = new UserRole();
        assignment.setUserId(userId);
        assignment.setRoleId(roleId);
        assignment.setOrganizationId(organizationId);
        assignment.setBranchId(branchId);
        assignment.setStatus(STATUS_ACTIVE);
        assignment.setAssignedAt(Instant.now());
        assignment.setAssignedBy(assignedBy);
        try {
            return userRoleRepository.save(assignment);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            Optional<UserRole> existingAssignment = userRoleRepository.findFirstByUserIdAndRoleIdAndStatus(userId,
                    roleId, STATUS_ACTIVE);
            return existingAssignment.orElseThrow(
                    () -> new IllegalStateException("Failed to create or find active user-role assignment"));
        }
    }

    /**
     * Ensures an active {@link UserBranch} assignment exists for the user at the
     * branch.
     */
    @Transactional
    public void ensureBranchAssignment(UUID userId, UUID organizationId, UUID branchId,
            UUID assignedBy) {
        if (branchId == null) {
            return;
        }
        if (userBranchRepository.existsByUserIdAndBranchIdAndStatus(userId, branchId, STATUS_ACTIVE)) {
            return;
        }
        UserBranch assignment = new UserBranch();
        assignment.setUserId(userId);
        assignment.setOrganizationId(organizationId);
        assignment.setBranchId(branchId);
        assignment.setStatus(STATUS_ACTIVE);
        assignment.setAssignedAt(Instant.now());
        assignment.setAssignedBy(assignedBy);
        userBranchRepository.save(assignment);
    }

    private void linkPermissions(Role role, Set<String> permissionCodes, Instant now) {
        if (permissionCodes.isEmpty()) {
            return;
        }
        List<Permission> resolved = permissionRepository.findByCodeIn(permissionCodes);
        Set<UUID> seen = new LinkedHashSet<>();
        List<RolePermission> links = new ArrayList<>();
        for (Permission permission : resolved) {
            if (!STATUS_ACTIVE.equals(permission.getStatus()) || !seen.add(permission.getId())) {
                continue;
            }
            RolePermission link = new RolePermission();
            link.setRoleId(role.getId());
            link.setPermissionId(permission.getId());
            link.setCreatedAt(now);
            links.add(link);
        }
        if (!links.isEmpty()) {
            rolePermissionRepository.saveAll(links);
        }
    }
}
