package com.hms.common.security;


import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
public class TenantAdministrationAccessService {
    private final AuthorizationService auth;
    private final PlatformAccessService platform;
    private final com.hms.branch.repository.BranchRepository branches;
    public TenantAdministrationAccessService(AuthorizationService auth, PlatformAccessService platform,
                                             com.hms.branch.repository.BranchRepository branches) {
        this.auth=auth; this.platform=platform;
        this.branches=branches;
    }
    public void permission(String permission) { auth.requirePermission(permission); }
    public UUID currentOrganizationOrAll() {
        return auth.hasRole("SUPER_ADMIN") || auth.hasRole("COMPANY_ADMIN") ? null : auth.requireOrganizationId();
    }
    public UUID currentCompanyOrAll() { return platform.currentCompanyOrAll(); }
    public void requireCompany(UUID id) { platform.requireCompany(id); }
    public void requireOrganization(UUID id) {
        if (auth.hasRole("SUPER_ADMIN") || auth.hasRole("COMPANY_ADMIN")) platform.requireOrganization(id);
        else auth.requireOrganizationMatch(id);
    }
    public void requireOrganizationCreation(UUID company) { platform.requireCompany(company); }
    public void requireBranch(UUID id) {
        if (auth.hasRole("SUPER_ADMIN") || auth.hasRole("COMPANY_ADMIN")) {
            var branch=branches.findById(id).orElseThrow(() -> new com.hms.common.exception.ResourceNotFoundException("BRANCH_NOT_FOUND","Branch not found"));
            requireOrganization(branch.getOrganization().getId());
        } else if (!auth.requireBranchId().equals(id)) {
            throw new com.hms.common.exception.ResourceNotFoundException("BRANCH_NOT_FOUND","Branch not found");
        }
    }
}
