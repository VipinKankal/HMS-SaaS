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
 * Provisions the organization-scoped roles used by hospital staff onboarding (FLOW-02).
 *
 * <p>When a hospital owner or administrator is invited/accepted, or a staff account is created,
 * the target role may not exist yet for that organization. This component find-or-creates the
 * role (as an {@code ORGANIZATION}-scoped system role) and links a curated permission set so the
 * new account immediately has a usable access context.</p>
 *
 * <p>Role provisioning deliberately bypasses {@code RoleService}/{@code UserRoleService} so that
 * hospital owners/admins never need {@code ROLE_CREATE}/{@code ROLE_ASSIGN} themselves. Privileged
 * platform roles ({@code SUPER_ADMIN}, {@code COMPANY_ADMIN}) are never provisioned here.</p>
 */
@Service
public class TenantRoleProvisioner {

    public static final String HOSPITAL_OWNER = "HOSPITAL_OWNER";
    public static final String HOSPITAL_ADMIN = "HOSPITAL_ADMIN";

    /** Staff roles a hospital owner/administrator may assign directly. */
    public static final Set<String> STAFF_ROLE_CODES = Set.of(
            "DOCTOR", "NURSE", "RECEPTIONIST", "LAB_TECHNICIAN", "RADIOLOGIST", "ACCOUNTANT");

    /** Roles that may only ever be assigned by a platform super administrator. */
    public static final Set<String> PRIVILEGED_ROLE_CODES = Set.of(
            "SUPER_ADMIN", "COMPANY_ADMIN", HOSPITAL_OWNER, HOSPITAL_ADMIN);

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String SCOPE_ORGANIZATION = "ORGANIZATION";

    public record RoleDefinition(String name, String description, Set<String> permissionCodes) { }

    private static final Map<String, RoleDefinition> CATALOG = Map.ofEntries(
            Map.entry(HOSPITAL_OWNER, new RoleDefinition("Hospital Owner",
                    "Owns a hospital organization and manages its administrators and staff",
                    Set.of("ORGANIZATION_VIEW", "BRANCH_VIEW", "USER_VIEW", "USER_CREATE",
                            "USER_UPDATE", "USER_DISABLE", "REPORT_QUERY", "AUDIT_VIEW",
                            "HOSPITAL_ADMIN_DASHBOARD", "STAFF_AUDIT_VIEW",
                            "DOCUMENT_VIEW", "DOCUMENT_UPLOAD", "DOCUMENT_DOWNLOAD", "DOCUMENT_DELETE"))),
            Map.entry(HOSPITAL_ADMIN, new RoleDefinition("Hospital Administrator",
                    "Administers a hospital branch and its staff accounts",
                    Set.of("ORGANIZATION_VIEW", "BRANCH_VIEW", "USER_VIEW", "USER_CREATE",
                            "USER_UPDATE", "USER_DISABLE", "REPORT_QUERY",
                            "HOSPITAL_ADMIN_DASHBOARD", "STAFF_AUDIT_VIEW",
                            "DOCUMENT_VIEW", "DOCUMENT_UPLOAD", "DOCUMENT_DOWNLOAD", "DOCUMENT_DELETE"))),
            Map.entry("DOCTOR", new RoleDefinition("Doctor", "Clinical practitioner",
                    Set.of("OPD_VIEW", "PATIENT_IDENTIFIER_VIEW", "PATIENT_VITAL_VIEW",
                            "PATIENT_VITAL_CREATE", "PATIENT_VITAL_UPDATE", "DOCTOR_VIEW",
                            "APPOINTMENT_VIEW", "CLINICAL_CONSULTATION_VIEW",
                            "CLINICAL_DIAGNOSIS_VIEW", "CLINICAL_PRESCRIPTION_VIEW",
                            "CLINICAL_NOTE_VIEW"))),
            Map.entry("NURSE", new RoleDefinition("Nurse", "Nursing care practitioner",
                    Set.of("OPD_VIEW", "PATIENT_IDENTIFIER_VIEW", "PATIENT_VITAL_VIEW",
                            "PATIENT_VITAL_CREATE", "PATIENT_VITAL_UPDATE",
                            "APPOINTMENT_VIEW", "CLINICAL_NOTE_VIEW"))),
            Map.entry("RECEPTIONIST", new RoleDefinition("Receptionist", "Front-desk registration, scheduling, and patient services",
                    Set.of("PATIENT_IDENTIFIER_VIEW", "PATIENT_IDENTIFIER_CREATE",
                            "PATIENT_IDENTIFIER_UPDATE", "APPOINTMENT_VIEW", "APPOINTMENT_CREATE",
                            "APPOINTMENT_UPDATE", "APPOINTMENT_CANCEL", "APPOINTMENT_CHECK_IN",
                            "RECEP_DASHBOARD_VIEW", "RECEP_PATIENT_VIEW", "RECEP_PATIENT_CREATE",
                            "RECEP_PATIENT_UPDATE", "RECEP_ADMISSION_VIEW", "RECEP_ADMISSION_CREATE",
                            "RECEP_BED_VIEW", "RECEP_DISCHARGE_VIEW",
                            "RECEP_BILL_VIEW", "RECEP_PAYMENT_VIEW", "RECEP_PAYMENT_CREATE",
                            "RECEP_REFUND_REQUEST", "RECEP_DOCUMENT_VIEW",
                            "RECEP_QUEUE_VIEW", "RECEP_TASK_VIEW", "RECEP_WORKLIST_VIEW",
                            "RECEP_HANDOVER_VIEW"))),
            Map.entry("LAB_TECHNICIAN", new RoleDefinition("Lab Technician", "Laboratory operations",
                    Set.of("LAB_ORDER_VIEW", "LAB_ORDER_CREATE", "LAB_RESULT_VIEW"))),
            Map.entry("RADIOLOGIST", new RoleDefinition("Radiologist", "Radiology operations",
                    Set.of("RADIOLOGY_ORDER_VIEW", "RADIOLOGY_REPORT_VIEW", "PACS_VIEW"))),
            Map.entry("ACCOUNTANT", new RoleDefinition("Accountant", "Financial reporting",
                    Set.of("PATIENT_CHARGE_CREATE", "PATIENT_CHARGE_UPDATE", "REPORT_QUERY",
                            "REPORT_EXPORT"))));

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
     * Returns the organization-scoped role for {@code roleCode}, creating it (with its curated
     * permission links) on first use. Falls back to a pre-existing global role with the same code.
     */
    @Transactional
    public Role ensureRole(UUID organizationId, String roleCode) {
        Optional<Role> existing = roleRepository.findFirstByOrganizationIdAndCode(organizationId, roleCode);
        if (existing.isPresent()) {
            return existing.get();
        }
        Optional<Role> global = roleRepository.findFirstByOrganizationIdIsNullAndCode(roleCode);
        if (global.isPresent()) {
            return global.get();
        }
        RoleDefinition definition = CATALOG.get(roleCode);
        if (definition == null) {
            throw new IllegalArgumentException("No role definition registered for " + roleCode);
        }
        Instant now = Instant.now();
        Role role = new Role();
        role.setOrganizationId(organizationId);
        role.setCode(roleCode);
        role.setName(definition.name());
        role.setDescription(definition.description());
        role.setScopeType(SCOPE_ORGANIZATION);
        role.setSystemRole(true);
        role.setStatus(STATUS_ACTIVE);
        role.setCreatedAt(now);
        role.setUpdatedAt(now);
        Role saved;
        try {
            saved = roleRepository.save(role);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            Optional<Role> existingRole = roleRepository.findFirstByOrganizationIdAndCode(organizationId, roleCode);
            if (existingRole.isPresent()) {
                return existingRole.get();
            }
            throw new IllegalStateException("Role creation race condition: " + e.getMessage());
        }
        linkPermissions(saved, definition.permissionCodes(), now);
        return saved;
    }

    /** Ensures an active {@link UserRole} assignment exists for the user, returning it. */
    @Transactional
    public UserRole ensureRoleAssignment(UUID userId, UUID organizationId, UUID roleId,
                                         UUID branchId, UUID assignedBy) {
        Optional<UserRole> existing =
                userRoleRepository.findFirstByUserIdAndRoleIdAndStatus(userId, roleId, STATUS_ACTIVE);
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
            Optional<UserRole> existingAssignment =
                    userRoleRepository.findFirstByUserIdAndRoleIdAndStatus(userId, roleId, STATUS_ACTIVE);
            return existingAssignment.orElseThrow(() -> e);
        }
    }

    /** Ensures an active {@link UserBranch} assignment exists for the user at the branch. */
    @Transactional
    public void ensureBranchAssignment(UUID userId, UUID organizationId, UUID branchId, UUID assignedBy) {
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
