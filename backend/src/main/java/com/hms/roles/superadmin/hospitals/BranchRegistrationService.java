package com.hms.roles.superadmin.hospitals;

import com.hms.common.idempotency.IdempotencyService;
import com.hms.modules.branch.dto.request.BranchRequest;
import com.hms.modules.branch.dto.response.BranchResponse;
import com.hms.modules.branch.service.BranchService;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.roles.superadmin.hospitals.dto.BranchRegistrationRequest;
import com.hms.roles.superadmin.hospitals.dto.BranchRegistrationResponse;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;

@Service
public class BranchRegistrationService {
    private final AuthorizationService authorization;
    private final IdempotencyService idempotency;
    private final BranchService branches;
    private final BranchOnboardingRepository onboardings;
    private final PlanRepository plans;
    private final OrganizationRepository organizations;

    public BranchRegistrationService(AuthorizationService authorization, IdempotencyService idempotency, BranchService branches,
            BranchOnboardingRepository onboardings, PlanRepository plans, OrganizationRepository organizations) {
        this.authorization = authorization; this.idempotency = idempotency; this.branches = branches;
        this.onboardings = onboardings; this.plans = plans; this.organizations = organizations;
    }

    public BranchRegistrationResponse register(String key, BranchRegistrationRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        var companyId = authorization.currentUser().companyId();
        return idempotency.executePlatform(key, "BRANCH_REGISTRATION", companyId, request,
                BranchRegistrationResponse.class, () -> registerTransactional(request));
    }

    @Transactional
    protected BranchRegistrationResponse registerTransactional(BranchRegistrationRequest request) {
        var result = new ArrayList<BranchResponse>();
        var organization = organizations.findById(request.organizationId()).orElseThrow(() ->
                new com.hms.common.exception.ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        Plan plan;
        try { plan = plans.findById(java.util.UUID.fromString(request.planId())).orElse(null); }
        catch (IllegalArgumentException ignored) { plan = null; }
        if (plan == null) plan = plans.findFirstByCompanyIdAndNameIgnoreCase(organization.getCompany().getId(), request.planId()).orElseThrow(() ->
                new com.hms.common.exception.ResourceNotFoundException("PLAN_NOT_FOUND", "Plan not found"));
        if (!"ACTIVE".equals(plan.getStatus())) throw new com.hms.common.exception.BusinessValidationException("PLAN_INACTIVE", "The selected plan is not active");
        var now = java.time.Instant.now();
        for (var branch : request.branches()) {
            if (!branch.visitRequired() && (branch.waiverReason() == null || branch.waiverReason().isBlank()))
                throw new com.hms.common.exception.BusinessValidationException("BRANCH_WAIVER_REASON_REQUIRED", "A waiver reason is required when a site visit is not required");
            BranchResponse saved = branches.create(new BranchRequest(request.organizationId(), branch.name(), null, null,
                    branch.phone(), branch.email(), branch.address(), null, branch.city(), branch.state(),
                    branch.country() == null || branch.country().isBlank() ? "India" : branch.country(), branch.pin(),
                    "Asia/Kolkata", "INACTIVE"));
            result.add(saved);
            BranchOnboarding onboarding = new BranchOnboarding();
            onboarding.setOrganizationId(request.organizationId()); onboarding.setBranchId(saved.id()); onboarding.setPlanId(plan.getId());
            onboarding.setBranchNameSnapshot(saved.name()); onboarding.setPlanNameSnapshot(plan.getName());
            onboarding.setStatus(BranchOnboarding.STATUS_PENDING_APPROVAL); onboarding.setVisitRequired(branch.visitRequired());
            onboarding.setVisitStatus(branch.visitRequired() ? "PENDING" : "NOT_REQUIRED");
            onboarding.setRequestSource("SUPER_ADMIN_ONBOARDING"); onboarding.setOnboardingStatus("IN_PROGRESS");
            onboarding.setClientInterestStatus("INTERESTED"); onboarding.setCreatedBy(authorization.currentUserId());
            onboarding.setCreatedAt(now); onboarding.setUpdatedAt(now);
            if (!branch.visitRequired()) {
                onboarding.setWaiverReason(branch.waiverReason().trim());
                onboarding.setWaiverAuthorizedBy(authorization.currentUserId()); onboarding.setWaiverAuthorizedAt(now);
            }
            onboardings.save(onboarding);
        }
        return new BranchRegistrationResponse(result);
    }
}
