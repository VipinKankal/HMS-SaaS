package com.hms.modules.audit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.modules.audit.service.AuditQueryService;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.security.AuthenticatedUser;
import com.hms.security.HmsAuthenticationToken;
import com.hms.security.rbac.service.TenantRoleProvisioner;
import com.hms.modules.staff.service.StaffAuditHistoryService;
import com.hms.testing.PostgresTestDatabase;

/**
 * Authorization-scope security tests for the audit surface.
 *
 * <p>Audits two distinct capabilities so branch administrators can never read beyond their
 * approved scope:</p>
 * <ul>
 *   <li>{@code AUDIT_VIEW} - the general audit log ({@code /api/v1/audit-logs}). It is
 *       branch-scoped: a caller only ever sees their own branch, never another branch of the
 *       same organization and never another tenant (organization-wide access is only granted
 *       through an explicit break-glass grant).</li>
 *   <li>{@code STAFF_AUDIT_VIEW} - the branch-scoped staff audit history
 *       ({@code /api/v1/staff/audit}), limited to staff/login account modules and the
 *       administrator's assigned branches.</li>
 * </ul>
 *
 * <p>The tests prove that a HOSPITAL_ADMIN holds {@code STAFF_AUDIT_VIEW} only (not the broad
 * {@code AUDIT_VIEW}), cannot reach the global audit log, and cannot read another branch's staff
 * audit records.</p>
 */
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN"})
@EnabledIf("databaseAvailable")
class HospitalAdminAuditScopeIntegrationTests {

    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }

    @Autowired JdbcTemplate jdbc;
    @Autowired AuditService service;
    @Autowired AuditQueryService queries;
    @Autowired StaffAuditHistoryService staffAudit;

    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    /**
     * Approved permission catalog: the administrator gets the dedicated staff-audit capability,
     * never the broad audit-log capability; the owner retains the broad capability.
     */
    @Test void hospitalAdministratorCatalogExcludesBroadAuditWhileOwnerRetainsIt() {
        assertThat(TenantRoleProvisioner.permissionCodesFor("HOSPITAL_ADMIN"))
                .contains("HOSPITAL_ADMIN_DASHBOARD", "STAFF_AUDIT_VIEW", "IPD_BED_TRANSFER")
                .doesNotContain("AUDIT_VIEW", "AUDIT_READ");
        assertThat(TenantRoleProvisioner.permissionCodesFor("HOSPITAL_OWNER"))
                .contains("AUDIT_VIEW", "STAFF_AUDIT_VIEW");
        assertThat(TenantRoleProvisioner.permissionCodesFor("RECEPTIONIST"))
                .contains("IPD_ADMISSION_CREATE", "IPD_BED_ASSIGN", "IPD_BED_TRANSFER", "IPD_DISCHARGE")
                .doesNotContain("IPD_ADMISSION_UPDATE", "IPD_BED_RELEASE",
                        "IPD_MEDICAL_CLEARANCE_APPROVE", "IPD_BILLING_CLEARANCE_APPROVE");
    }

    /**
     * {@code AUDIT_VIEW} is branch-scoped: it never returns another branch of the same
     * organization and never returns another organization's records.
     */
    @Test void auditViewIsBranchScopedNotOrganizationWideOrGlobal() {
        UUID org = UUID.randomUUID();
        UUID branchA = UUID.randomUUID();
        UUID branchB = UUID.randomUUID();
        UUID otherOrg = UUID.randomUUID();
        UUID otherBranch = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        UUID rowA = UUID.randomUUID();
        UUID rowB = UUID.randomUUID();
        UUID rowOther = UUID.randomUUID();

        authenticate(org, branchA, user, Set.of("HOSPITAL_OWNER"), Set.of("AUDIT_VIEW"));
        service.record(AuditService.AuditEntry.of("TEST", "CREATE", "Test", rowA));
        authenticate(org, branchB, user, Set.of("HOSPITAL_OWNER"), Set.of("AUDIT_VIEW"));
        service.record(AuditService.AuditEntry.of("TEST", "CREATE", "Test", rowB));
        authenticate(otherOrg, otherBranch, user, Set.of("HOSPITAL_OWNER"), Set.of("AUDIT_VIEW"));
        service.record(AuditService.AuditEntry.of("TEST", "CREATE", "Test", rowOther));

        authenticate(org, branchA, user, Set.of("HOSPITAL_OWNER"), Set.of("AUDIT_VIEW"));
        List<UUID> visible = queries.list(0, 100).content().stream()
.map(auditLog -> auditLog.entityId()).toList();
        assertThat(visible).contains(rowA).doesNotContain(rowB, rowOther);
    }

    /**
     * A hospital administrator does not hold {@code AUDIT_VIEW}, so the global audit endpoint is
     * denied outright. This is what prevents reach into organization-wide or cross-branch audit.
     */
    @Test void hospitalAdministratorCannotReadTheGlobalAuditLog() {
        UUID org = UUID.randomUUID();
        UUID branch = UUID.randomUUID();
        UUID admin = UUID.randomUUID();

        authenticate(org, branch, admin, Set.of("HOSPITAL_ADMIN"), Set.of("STAFF_AUDIT_VIEW"));
        assertThatThrownBy(() -> queries.list(0, 20))
                .isInstanceOf(AuthorizationException.class)
                .hasMessageContaining("AUDIT_VIEW");

        authenticate(org, branch, admin, Set.of("HOSPITAL_ADMIN"), Set.of());
        assertThatThrownBy(() -> queries.list(0, 20))
                .isInstanceOf(AuthorizationException.class);
    }

    /**
     * The administrator's staff audit history is confined to the branches assigned to them; a
     * staff record written in another branch of the same organization must not be visible.
     */
    @Test void hospitalAdministratorStaffAuditIsConfinedToAssignedBranches() {
        UUID org = UUID.randomUUID();
        UUID branchA = UUID.randomUUID();
        UUID branchB = UUID.randomUUID();
        UUID admin = UUID.randomUUID();

        jdbc.update("INSERT INTO user_branches (id,user_id,organization_id,branch_id,status,assigned_at,assigned_by)"
                        + " VALUES (?,?,?,?, 'ACTIVE', now(), ?)",
                UUID.randomUUID(), admin, org, branchA, admin);

        UUID rowA = UUID.randomUUID();
        UUID rowB = UUID.randomUUID();
        authenticate(org, branchA, UUID.randomUUID(), Set.of("HOSPITAL_ADMIN"), Set.of("STAFF_AUDIT_VIEW"));
        service.record(AuditService.AuditEntry.of("STAFF", "STAFF_ONBOARDED", "User", rowA));
        authenticate(org, branchB, UUID.randomUUID(), Set.of("HOSPITAL_ADMIN"), Set.of("STAFF_AUDIT_VIEW"));
        service.record(AuditService.AuditEntry.of("STAFF", "STAFF_ONBOARDED", "User", rowB));

        authenticate(org, branchA, admin, Set.of("HOSPITAL_ADMIN"), Set.of("STAFF_AUDIT_VIEW"));
        List<UUID> visible = staffAudit.history(0, 100).content().stream()
.map(auditLog -> auditLog.entityId()).toList();
        assertThat(visible).contains(rowA).doesNotContain(rowB);
    }

    private void authenticate(UUID org, UUID branch, UUID user, Set<String> roles, Set<String> permissions) {
        SecurityContextHolder.getContext().setAuthentication(new HmsAuthenticationToken(
                new AuthenticatedUser(user, org, branch, roles, permissions, 0),
                List.of(), null));
    }
}

