package com.hms.roles.superadmin.hospitals;

import com.hms.common.code.DisplayCodeService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.idempotency.IdempotencyService;
import com.hms.modules.branch.dto.request.BranchRequest;
import com.hms.modules.branch.dto.response.BranchResponse;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.branch.service.BranchService;
import com.hms.modules.invitation.dto.request.HospitalOwnerInvitationRequest;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.roles.superadmin.hospitals.dto.BranchRegistrationRequest;
import com.hms.roles.superadmin.hospitals.dto.BranchRegistrationResponse;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class BranchRegistrationService {
    private static final String ROLE_HOSPITAL_OWNER = "HOSPITAL_OWNER";
    private static final String REQUEST_SOURCE_SUPER_ADMIN_ONBOARDING = "SUPER_ADMIN_ONBOARDING";
    private static final String STATUS_PENDING = "PENDING";

    private final AuthorizationService authorization;
    private final IdempotencyService idempotency;
    private final BranchService branches;
    private final BranchRepository branchRepository;
    private final BranchOnboardingRepository onboardings;
    private final SubscriptionRepository subscriptions;
    private final PlanRepository plans;
    private final OrganizationRepository organizations;
    private final DisplayCodeService displayCodes;
    private final HospitalOwnerInvitationService invitations;

    public BranchRegistrationService(AuthorizationService authorization, IdempotencyService idempotency, BranchService branches,
            BranchRepository branchRepository, BranchOnboardingRepository onboardings, SubscriptionRepository subscriptions,
            PlanRepository plans, OrganizationRepository organizations, DisplayCodeService displayCodes,
            HospitalOwnerInvitationService invitations) {
        this.authorization = authorization; this.idempotency = idempotency; this.branches = branches;
        this.branchRepository = branchRepository; this.onboardings = onboardings; this.subscriptions = subscriptions;
        this.plans = plans; this.organizations = organizations; this.displayCodes = displayCodes;
        this.invitations = invitations;
    }

    public BranchRegistrationResponse register(String key, BranchRegistrationRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        var companyId = authorization.currentUser().companyId();
        return idempotency.executePlatform(key, "BRANCH_REGISTRATION", companyId, request,
                BranchRegistrationResponse.class, () -> registerTransactional(request));
    }

    @Transactional
    protected BranchRegistrationResponse registerTransactional(BranchRegistrationRequest request) {
        var organization = organizations.findById(request.organizationId()).orElseThrow(() ->
                new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        Plan plan;
        try { plan = plans.findById(java.util.UUID.fromString(request.planId())).orElse(null); }
        catch (IllegalArgumentException ignored) { plan = null; }
        if (plan == null) plan = plans.findFirstByCompanyIdAndNameIgnoreCase(organization.getCompany().getId(), request.planId()).orElseThrow(() ->
                new ResourceNotFoundException("PLAN_NOT_FOUND", "Plan not found"));
        if (!"ACTIVE".equals(plan.getStatus())) throw new BusinessValidationException("PLAN_INACTIVE", "The selected plan is not active");

        boolean anyMain = request.branches().stream().anyMatch(b -> Boolean.TRUE.equals(b.mainBranch()));
        long mainCount = request.branches().stream().filter(b -> Boolean.TRUE.equals(b.mainBranch())).count();
        if (mainCount > 1) {
            throw new BusinessValidationException("DUPLICATE_MAIN_BRANCH", "Only one Main Branch is allowed per hospital");
        }
        if (anyMain && branchRepository.existsByOrganizationIdAndMainBranch(organization.getId())) {
            throw new BusinessValidationException("DUPLICATE_MAIN_BRANCH", "This hospital already has a Main Branch");
        }

        var result = new ArrayList<BranchResponse>();
        var now = java.time.Instant.now();
        for (var branch : request.branches()) {
            if (!Boolean.TRUE.equals(branch.visitRequired()) && (branch.waiverReason() == null || branch.waiverReason().isBlank()))
                throw new BusinessValidationException("BRANCH_WAIVER_REASON_REQUIRED", "A waiver reason is required when a site visit is not required");
            BranchResponse saved = branches.create(new BranchRequest(request.organizationId(), branch.name(), null, null,
                    branch.phone(), branch.email(), branch.address(), null, branch.city(), branch.state(),
                    branch.country() == null || branch.country().isBlank() ? "India" : branch.country(), branch.pin(),
                    "Asia/Kolkata", "INACTIVE", branch.mainBranch()));
            result.add(saved);

            BranchOnboarding onboarding = new BranchOnboarding();
            onboarding.setOrganizationId(request.organizationId()); onboarding.setBranchId(saved.id()); onboarding.setPlanId(plan.getId());
            onboarding.setBranchNameSnapshot(saved.name()); onboarding.setPlanNameSnapshot(plan.getName());
            onboarding.setStatus(BranchOnboarding.STATUS_PENDING_APPROVAL); onboarding.setVisitRequired(branch.visitRequired() == null ? false : branch.visitRequired());
            onboarding.setVisitStatus(Boolean.TRUE.equals(branch.visitRequired()) ? "PENDING" : "NOT_REQUIRED");
            onboarding.setRequestSource(REQUEST_SOURCE_SUPER_ADMIN_ONBOARDING); onboarding.setOnboardingStatus("IN_PROGRESS");
            onboarding.setClientInterestStatus("INTERESTED"); onboarding.setCreatedBy(authorization.currentUserId());
            onboarding.setCreatedAt(now); onboarding.setUpdatedAt(now);
            if (!Boolean.TRUE.equals(branch.visitRequired())) {
                onboarding.setWaiverReason(branch.waiverReason().trim());
                onboarding.setWaiverAuthorizedBy(authorization.currentUserId()); onboarding.setWaiverAuthorizedAt(now);
            }
            onboardings.save(onboarding);

            Subscription subscription = new Subscription();
            subscription.setCode(displayCodes.next("subscription_code_seq", "SUB-"));
            subscription.setOrganizationId(organization.getId());
            subscription.setBranchId(saved.id());
            subscription.setPlanId(plan.getId());
            subscription.setStatus(STATUS_PENDING);
            subscription.setStartAt(null);
            subscription.setPriceSnapshot(plan.getPrice());
            subscription.setCurrencyCode(plan.getCurrencyCode());
            subscription.setCreatedAt(now); subscription.setUpdatedAt(now);
            subscriptions.save(subscription);
        }

        // Flow 1 (SUPER_ADMIN_ONBOARDING): immediately enqueue the Owner Account Setup
        // Invitation email to the registered Owner email. Flow 2 must not trigger this.
        String ownerEmail = organization.getOwnerEmail();
        if (ownerEmail != null && !ownerEmail.isBlank()) {
            invitations.create(new HospitalOwnerInvitationRequest(
                    organization.getId(), ownerEmail, ROLE_HOSPITAL_OWNER, null));
        }

        return new BranchRegistrationResponse(result);
    }
}
