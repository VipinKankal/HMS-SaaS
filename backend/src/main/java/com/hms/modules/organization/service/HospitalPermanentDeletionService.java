package com.hms.modules.organization.service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.TenantAdministrationAccessService;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;

/**
 * Deletes one selected tenant, never a platform record.  Operational tenant data is
 * removed explicitly and in dependency order; clinical data remains a deliberate
 * retention blocker rather than being cascaded accidentally.
 */
@Service
public class HospitalPermanentDeletionService {
    private final OrganizationRepository organizations;
    private final BranchRepository branches;
    private final TenantAdministrationAccessService access;
    private final JdbcTemplate jdbc;

    public HospitalPermanentDeletionService(OrganizationRepository organizations, BranchRepository branches,
                                             TenantAdministrationAccessService access, JdbcTemplate jdbc) {
        this.organizations = organizations; this.branches = branches; this.access = access; this.jdbc = jdbc;
    }

    @Transactional
    public void delete(UUID organizationId, String confirmedName) {
        access.requireSuperAdministrator();
        access.permission("ORGANIZATION_DELETE");
        Organization organization = organizations.findById(organizationId).orElseThrow(() ->
                new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        access.requireOrganization(organizationId);
        if (!organization.getName().equals(confirmedName)) {
            throw new BusinessValidationException("ORGANIZATION_DELETE_CONFIRMATION_MISMATCH",
                    "Type the selected hospital name exactly to confirm permanent deletion");
        }
        List<String> blockers = retentionBlockers(organizationId);
        if (!blockers.isEmpty()) {
            throw new ConflictException("HOSPITAL_DELETION_RETENTION_BLOCKED",
                    "Permanent deletion is blocked by retained tenant records: " + String.join(", ", blockers)
                            + ". Resolve the retention decision and external cleanup before retrying.");
        }
        deleteOperationalTenantData(organizationId);
        // Branches are deleted only after records which can reference them are gone.
        branches.deleteAll(branches.findByOrganizationIdAndStatusOrderByNameAsc(organizationId, "ACTIVE"));
        branches.deleteAll(branches.findByOrganizationIdAndStatusOrderByNameAsc(organizationId, "INACTIVE"));
        branches.flush();
        organizations.delete(organization);
        organizations.flush();
    }

    private List<String> retentionBlockers(UUID organizationId) {
        List<String> blockers = new ArrayList<>();
        addIfPresent(blockers, organizationId, "documents/external file references", "documents");
        addIfPresent(blockers, organizationId, "patients or clinical records", "patients");
        return blockers;
    }

    private void deleteOperationalTenantData(UUID organizationId) {
        // All table names are compile-time constants.  No request value is used as SQL.
        jdbc.update("delete from notification_logs where notification_id in (select id from notifications where organization_id = ?)", organizationId);
        jdbc.update("delete from branch_onboarding where organization_id = ?", organizationId);
        jdbc.update("delete from visit_usage_records where organization_id = ?", organizationId);
        jdbc.update("delete from owner_usage_alerts where organization_id = ?", organizationId);
        jdbc.update("delete from notifications where organization_id = ?", organizationId);
        // Audit records are append-only by database policy.  They have no FK to the
        // organization and are intentionally retained as the deletion audit trail.
        jdbc.update("delete from staff_invitations where organization_id = ?", organizationId);
        jdbc.update("delete from hospital_owner_invitations where organization_id = ?", organizationId);
        jdbc.update("delete from hospital_urls where organization_id = ?", organizationId);
        jdbc.update("delete from subscriptions where organization_id = ?", organizationId);
        // Branch-scoped plans belong to the tenant branch. Remove only those plans
        // and their feature links; platform plans with a null branch_id stay intact.
        jdbc.update("""
                delete from plan_features pf
                using plans p, branches b
                where pf.plan_id = p.id and p.branch_id = b.id and b.organization_id = ?
                """, organizationId);
        jdbc.update("""
                delete from plans p
                using branches b
                where p.branch_id = b.id and b.organization_id = ?
                """, organizationId);
        jdbc.update("delete from hospital_settings where organization_id = ?", organizationId);
    }

    private void addIfPresent(List<String> blockers, UUID organizationId, String label, String table) {
        Integer count = jdbc.queryForObject("select count(*) from " + table + " where organization_id = ?", Integer.class, organizationId);
        if (count != null && count > 0) blockers.add(label);
    }
}
