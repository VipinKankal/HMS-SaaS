package com.hms.roles.superadmin.hospitals;

import com.hms.common.code.DisplayCodeService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.idempotency.IdempotencyService;
import com.hms.modules.branch.dto.request.BranchRequest;
import com.hms.modules.branch.dto.response.BranchResponse;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.branch.service.BranchService;
import com.hms.modules.branch.mapper.BranchMapper;
import com.hms.modules.invitation.dto.request.HospitalOwnerInvitationRequest;
import com.hms.modules.invitation.dto.response.HospitalOwnerInvitationResponse;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.hospitalurl.service.HospitalUrlService;
import com.hms.modules.timeline.entity.BranchSetupStep;
import com.hms.modules.timeline.repository.BranchSetupStepRepository;
import com.hms.roles.superadmin.hospitals.dto.BranchRegistrationRequest;
import com.hms.roles.superadmin.hospitals.dto.BranchRegistrationResponse;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;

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
    private final HospitalUrlService hospitalUrls;
    private final BranchSetupStepRepository branchSetupSteps;

    public BranchRegistrationService(AuthorizationService authorization, IdempotencyService idempotency, BranchService branches,
            BranchRepository branchRepository, BranchOnboardingRepository onboardings, SubscriptionRepository subscriptions,
            PlanRepository plans, OrganizationRepository organizations, DisplayCodeService displayCodes,
            HospitalOwnerInvitationService invitations, HospitalUrlService hospitalUrls,
            BranchSetupStepRepository branchSetupSteps) {
        this.authorization = authorization; this.idempotency = idempotency; this.branches = branches;
        this.branchRepository = branchRepository; this.onboardings = onboardings; this.subscriptions = subscriptions;
        this.plans = plans; this.organizations = organizations; this.displayCodes = displayCodes;
        this.invitations = invitations;
        this.hospitalUrls = hospitalUrls;
        this.branchSetupSteps = branchSetupSteps;
    }

    public BranchRegistrationResponse register(String key, BranchRegistrationRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        return idempotency.executePlatform(key, "BRANCH_REGISTRATION", request,
                BranchRegistrationResponse.class, () -> registerTransactional(request));
    }

    @Transactional
    protected BranchRegistrationResponse registerTransactional(BranchRegistrationRequest request) {
        var organization = organizations.findByIdForUpdate(request.organizationId()).orElseThrow(() ->
                new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        if (!Organization.SETUP_PENDING.equals(organization.getHospitalSetupStatus())) {
            throw new ConflictException("BRANCH_SETUP_ALREADY_COMPLETED", "Branch setup has already been submitted for this hospital");
        }
        Plan plan;
        try { plan = plans.findById(java.util.UUID.fromString(request.planId())).orElse(null); }
        catch (IllegalArgumentException ignored) { plan = null; }
        if (plan == null) plan = plans.findFirstByNameIgnoreCase(request.planId()).orElseThrow(() ->
                new ResourceNotFoundException("PLAN_NOT_FOUND", "Plan not found"));
        if (!"ACTIVE".equals(plan.getStatus())) throw new BusinessValidationException("PLAN_INACTIVE", "The selected plan is not active");

        boolean anyMain = request.branches().stream().anyMatch(b -> Boolean.TRUE.equals(b.mainBranch()));
        long mainCount = request.branches().stream().filter(b -> Boolean.TRUE.equals(b.mainBranch())).count();
        if (mainCount != 1) {
            throw new BusinessValidationException("MAIN_BRANCH_REQUIRED", "Exactly one Main Branch is required for initial hospital setup");
        }
        if (anyMain && branchRepository.existsByOrganizationIdAndMainBranch(organization.getId())) {
            throw new BusinessValidationException("DUPLICATE_MAIN_BRANCH", "This hospital already has a Main Branch");
        }

        var result = new ArrayList<BranchResponse>();
        var now = java.time.Instant.now();
        for (var branch : request.branches()) {
            BranchResponse saved = branches.create(new BranchRequest(request.organizationId(), branch.name(), null, null,
                    branch.phone(), branch.email(), branch.address(), null, branch.city(), branch.state(),
                    branch.country() == null || branch.country().isBlank() ? "India" : branch.country(), branch.pin(),
                    "Asia/Kolkata", "INACTIVE", branch.mainBranch()));
            var branchEntity = branchRepository.findById(saved.id()).orElseThrow(() ->
                    new ResourceNotFoundException("BRANCH_NOT_FOUND", "Newly registered branch could not be reloaded"));
            boolean noVisit = !Boolean.TRUE.equals(branch.visitRequired());
            branchEntity.setSetupStatus(com.hms.modules.branch.entity.Branch.SETUP_COMPLETED);
            result.add(BranchMapper.toResponse(branchEntity));
            recordInitialSetupSteps(saved.id(), now);

            BranchOnboarding onboarding = new BranchOnboarding();
            onboarding.setOrganizationId(request.organizationId()); onboarding.setBranchId(saved.id()); onboarding.setPlanId(plan.getId());
            onboarding.setBranchNameSnapshot(saved.name()); onboarding.setPlanNameSnapshot(plan.getName());
            onboarding.setStatus(noVisit ? BranchOnboarding.STATUS_SUBMITTED : BranchOnboarding.STATUS_PENDING_APPROVAL); onboarding.setVisitRequired(!noVisit);
            onboarding.setVisitStatus(Boolean.TRUE.equals(branch.visitRequired()) ? "PENDING" : "NOT_REQUIRED");
            onboarding.setRequestSource(REQUEST_SOURCE_SUPER_ADMIN_ONBOARDING); onboarding.setOnboardingStatus("IN_PROGRESS");
            onboarding.setClientInterestStatus("INTERESTED"); onboarding.setCreatedBy(authorization.currentUserId());
            onboarding.setCreatedAt(now); onboarding.setUpdatedAt(now);

            Subscription subscription = new Subscription();
            subscription.setCode(displayCodes.next("subscription_code_seq", "SUB-"));
            subscription.setOrganizationId(organization.getId());
            subscription.setBranchId(saved.id());
            subscription.setPlanId(plan.getId());
            subscription.setStatus(STATUS_PENDING);
            subscription.setActivationWorkflow("SUPER_ADMIN_ONBOARDING_ADMIN_LOGIN");
            subscription.setStartAt(null);
            subscription.setPriceSnapshot(plan.getPrice());
            subscription.setCurrencyCode(plan.getCurrencyCode());
            subscription.setCreatedAt(now); subscription.setUpdatedAt(now);
            Subscription savedSubscription = subscriptions.save(subscription);
            onboarding.setSubscriptionId(savedSubscription.getId());
            onboardings.save(onboarding);
        }

        String ownerEmail = organization.getOwnerEmail();
        if (ownerEmail == null || ownerEmail.isBlank()) {
            throw new BusinessValidationException("OWNER_EMAIL_MISSING",
                    "The hospital must have an owner email before branch setup can be submitted");
        }
        // Registration setup completion does not authorize the branch for operations.
        var reservedHospitalUrl = hospitalUrls.getUrlByOrganization(organization.getId());
        String mainBranchName = request.branches().stream()
                .filter(branch -> Boolean.TRUE.equals(branch.mainBranch()))
                .filter(branchEntry -> branchEntry != null)
                .map(branchEntry -> branchEntry.name())
                .findFirst().orElse("Main Branch");
        HospitalOwnerInvitationResponse ownerInvitation = invitations.create(
                new HospitalOwnerInvitationRequest(organization.getId(), ownerEmail, ROLE_HOSPITAL_OWNER, null),
                now.plusSeconds(5), java.util.Map.of(
                        "mainBranchName", mainBranchName,
                        "hospitalUrl", reservedHospitalUrl.getFullUrl()));

        organization.setHospitalSetupStatus(Organization.SETUP_COMPLETED);
        organizations.save(organization);

        return new BranchRegistrationResponse(result, ownerInvitation);
    }

    private void recordInitialSetupSteps(java.util.UUID branchId, java.time.Instant completedAt) {
        String[] stepNames = {"Branch Structure", "Register Branch", "Subscription Selection", "Owner Invitation", "Branch Setup Completed"};
        for (int index = 0; index < stepNames.length; index++) {
            int stepNumber = index + 1;
            BranchSetupStep step = branchSetupSteps.findByBranchIdAndStepNumber(branchId, stepNumber)
                    .orElseGet(BranchSetupStep::new);
            step.setBranchId(branchId);
            step.setStepNumber(stepNumber);
            step.setStepName(stepNames[index]);
            step.setStatus("COMPLETED");
            step.setCompletedAt(completedAt);
            branchSetupSteps.save(step);
        }
    }
}
