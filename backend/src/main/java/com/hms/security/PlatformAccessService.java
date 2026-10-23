package com.hms.security;





import org.springframework.stereotype.Service;
import java.util.UUID;

import com.hms.common.exception.AuthorizationException;
/** Platform administration is distinct from hospital operation permissions. */
@Service
public class PlatformAccessService {
    private final AuthorizationService auth;
    private final com.hms.modules.organization.repository.OrganizationRepository organizations;
    private final com.hms.modules.branch.repository.BranchRepository branches;
    public PlatformAccessService(AuthorizationService auth, com.hms.modules.organization.repository.OrganizationRepository organizations,
                                 com.hms.modules.branch.repository.BranchRepository branches) {
        this.auth=auth; this.organizations=organizations; this.branches=branches;
    }
    public void requireAdministrator() { auth.requireAnyRole("SUPER_ADMIN"); }
    public void requireSuperAdministrator() { auth.requireRole("SUPER_ADMIN"); }
    public UUID currentCompanyOrAll() {
        requireAdministrator();
        if (auth.hasRole("SUPER_ADMIN")) return null;
        UUID company = auth.currentUser().companyId();
        if (company == null) throw new AuthorizationException("COMPANY_CONTEXT_REQUIRED", "Company context is required");
        return company;
    }
    /**
     * Returns the caller's organization when it is a hospital-scoped identity (owner or
     * administrator), or {@code null} for a platform administrator / unauthenticated caller.
     * Used to scope read-only operations (e.g. subscription lookup) to the caller's own hospital
     * without granting platform administration.
     */
    public UUID currentOrganizationOrNull() {
        return auth.currentUserOptional()
                .filter(user -> !user.hasRole("SUPER_ADMIN"))
                .flatMap(user -> user.organization())
                .orElse(null);
    }
    public void requireCompany(UUID company) {
        requireAdministrator();
        UUID current = currentCompanyOrAll();
        if (current != null && !current.equals(company)) throw new AuthorizationException("COMPANY_ACCESS_DENIED", "Company access denied");
    }
    public void requireOrganization(UUID organization) {
        var org=organizations.findById(organization).orElseThrow(() -> new com.hms.common.exception.ResourceNotFoundException("ORGANIZATION_NOT_FOUND","Organization not found"));
        requireCompany(org.getCompany().getId());
    }
    public void requireBranch(UUID organization, UUID branch) {
        branches.findById(branch).filter(b -> organization.equals(b.getOrganization().getId()))
                .orElseThrow(() -> new com.hms.common.exception.ResourceNotFoundException("BRANCH_NOT_FOUND","Branch not found"));
    }
    public void requirePlanOrganization(com.hms.roles.superadmin.plans.entity.Plan plan, UUID organization) {
        var org=organizations.findById(organization).orElseThrow(() -> new com.hms.common.exception.ResourceNotFoundException("ORGANIZATION_NOT_FOUND","Organization not found"));
        if (plan.getCompany()==null || !org.getCompany().getId().equals(plan.getCompany().getId()) || !"ACTIVE".equals(plan.getStatus()))
            throw new com.hms.common.exception.BusinessValidationException("SUBSCRIPTION_PLAN_INVALID","Plan is not active for this organization");
    }
}
