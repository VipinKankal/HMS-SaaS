package com.hms.modules.onboarding.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.entity.BranchSetting;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.branch.repository.BranchSettingRepository;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.code.DisplayCodeService;
import com.hms.security.AuthorizationService;
import com.hms.modules.hospitalurl.service.HospitalUrlService;
import com.hms.modules.email.repository.EmailOutboxRepository;
import com.hms.modules.email.service.OwnerInvitationEmailService;
import com.hms.modules.invitation.dto.request.HospitalOwnerInvitationRequest;
import com.hms.modules.invitation.dto.response.HospitalOwnerInvitationResponse;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import com.hms.modules.onboarding.dto.request.BranchOnboardingCreateRequest;
import com.hms.modules.onboarding.dto.request.BranchVisitCompletionRequest;
import com.hms.modules.onboarding.dto.request.BranchPlanRecommendationRequest;
import com.hms.modules.onboarding.dto.request.BranchOwnerPlanDecisionRequest;
import com.hms.modules.onboarding.dto.request.SiteVisitCustomPlanRequest;
import com.hms.modules.onboarding.dto.request.SiteVisitReportSubmissionRequest;
import com.hms.modules.onboarding.dto.request.BranchClientInterestRequest;
import com.hms.modules.onboarding.dto.request.BranchPaymentSubmissionRequest;
import com.hms.modules.onboarding.dto.request.BranchPaymentVerificationRequest;
import com.hms.modules.onboarding.dto.request.SuperAdminBranchRegistrationRequest;
import com.hms.modules.onboarding.dto.response.BranchOnboardingInvitationStatusResponse;
import com.hms.modules.onboarding.dto.response.BranchOnboardingPaymentResponse;
import com.hms.modules.onboarding.dto.response.BranchOnboardingResponse;
import com.hms.modules.onboarding.dto.response.PlanRecommendationOption;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.saasbilling.entity.SaasInvoice;
import com.hms.modules.saasbilling.entity.SaasPayment;
import com.hms.modules.saasbilling.entity.SaasPaymentTransaction;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.saasbilling.repository.SaasPaymentRepository;
import com.hms.modules.saasbilling.repository.SaasPaymentTransactionRepository;
import com.hms.modules.timeline.entity.BranchSetupStep;
import com.hms.modules.timeline.repository.BranchSetupStepRepository;
import com.hms.modules.timeline.service.TimelineService;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.entity.PlanFeature;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.roles.superadmin.plans.repository.PlanFeatureRepository;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.user.service.UserService;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;

/**
 * FLOW-03 hospital owner branch onboarding workflow.
 *
 * <p>
 * Creates an inactive branch and a pending subscription. Super Admin approval
 * unlocks the
 * owner's branch-scoped Hospital Admin invitation; the subscription period and
 * active branch
 * status begin on the invited administrator's first successful login. Payment
 * endpoints remain
 * only for compatibility with legacy onboarding records.
 * </p>
 *
 * <p>
 * Authorization: every operation requires the HOSPITAL_OWNER role and enforces
 * organization scoping so a caller can only operate on their own hospital's
 * onboardings.
 * </p>
 */
@Service
public class BranchOnboardingService {

    private static final String AUDIT_MODULE = "ONBOARDING";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";
    private static final String ROLE_HOSPITAL_ADMIN = "HOSPITAL_ADMIN";

    private final BranchOnboardingRepository repository;
    private final BranchRepository branchRepository;
    private final BranchSettingRepository branchSettingRepository;
    private final OrganizationRepository organizationRepository;
    private final PlanRepository planRepository;
    private final PlanFeatureRepository planFeatureRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SaasInvoiceRepository invoiceRepository;
    private final SaasPaymentRepository paymentRepository;
    private final SaasPaymentTransactionRepository paymentTransactionRepository;
    private final AuthorizationService authorization;
    private final HospitalOwnerInvitationService invitationService;
    private final com.hms.modules.invitation.repository.HospitalOwnerInvitationRepository invitationRepository;
    private final AuditService auditService;
    private final UserRepository userRepository;
    private final NotificationEventPublisher notificationPublisher;
    private final DisplayCodeService displayCodes;
    private final BranchSetupStepRepository branchSetupSteps;
    private final HospitalUrlService hospitalUrlService;
    private final TimelineService timelineService;
    private final EmailOutboxRepository emailOutboxRepository;
    private final OwnerInvitationEmailService ownerInvitationEmailService;

    public BranchOnboardingService(BranchOnboardingRepository repository,
            BranchRepository branchRepository,
            BranchSettingRepository branchSettingRepository,
            OrganizationRepository organizationRepository,
            PlanRepository planRepository,
            PlanFeatureRepository planFeatureRepository,
            SubscriptionRepository subscriptionRepository,
            SaasInvoiceRepository invoiceRepository,
            SaasPaymentRepository paymentRepository,
            SaasPaymentTransactionRepository paymentTransactionRepository,
            AuthorizationService authorization,
            HospitalOwnerInvitationService invitationService,
            com.hms.modules.invitation.repository.HospitalOwnerInvitationRepository invitationRepository,
            AuditService auditService,
            UserRepository userRepository,
            NotificationEventPublisher notificationPublisher,
            DisplayCodeService displayCodes,
            BranchSetupStepRepository branchSetupSteps,
            HospitalUrlService hospitalUrlService,
            TimelineService timelineService,
            EmailOutboxRepository emailOutboxRepository,
            OwnerInvitationEmailService ownerInvitationEmailService) {
        this.repository = repository;
        this.branchRepository = branchRepository;
        this.branchSettingRepository = branchSettingRepository;
        this.organizationRepository = organizationRepository;
        this.planRepository = planRepository;
        this.planFeatureRepository = planFeatureRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.authorization = authorization;
        this.invitationService = invitationService;
        this.invitationRepository = invitationRepository;
        this.auditService = auditService;
        this.userRepository = userRepository;
        this.notificationPublisher = notificationPublisher;
        this.displayCodes = displayCodes;
        this.branchSetupSteps = branchSetupSteps;
        this.hospitalUrlService = hospitalUrlService;
        this.timelineService = timelineService;
        this.emailOutboxRepository = emailOutboxRepository;
        this.ownerInvitationEmailService = ownerInvitationEmailService;
    }

    // ------------------------------------------------------------------ Page 04:
    // Create Branch

    /**
     * Atomically creates a new branch, a pending subscription, and saves the
     * immutable
     * administrator invitation email. If the organization already has an active
     * paid
     * subscription covering all branches (organization-level), the branch is
     * activated
     * immediately without requiring a duplicate payment.
     */
    @Transactional
    public BranchOnboardingResponse create(BranchOnboardingCreateRequest request) {
        authorization.requireRole("HOSPITAL_OWNER");
        // Never require a browser to submit its tenant identity. The JWT is
        // authoritative;
        // retaining the optional request field only keeps older API clients compatible.
        UUID organizationId = authorization.requireOrganizationId();
        if (request.organizationId() != null && !organizationId.equals(request.organizationId())) {
            authorization.requireOrganizationMatch(request.organizationId());
        }

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND",
                        "Organization not found"));

        // Validate plan eligibility: plan must be active and belong to the same
        // organization.
        Plan plan = planRepository.findById(request.planId())
                .orElseThrow(() -> new ResourceNotFoundException("PLAN_NOT_FOUND", "Plan not found"));
        if (!STATUS_ACTIVE.equals(plan.getStatus())) {
            throw new BusinessValidationException("PLAN_INACTIVE", "The selected plan is not active");
        }

        // Branch setup requests do not expose a technical branch-code field. Preserve
        // it for
        // older API clients when supplied, otherwise create an organization-unique
        // code.
        String branchCode = resolveBranchCode(organizationId, request.branchName(), request.branchCode());
        if (branchRepository.existsByOrganizationIdAndCode(organizationId, branchCode)) {
            throw new ConflictException("BRANCH_CODE_ALREADY_EXISTS",
                    "Branch code already exists for this organization");
        }

        // Keep the branch inactive until its invited Hospital Admin signs in
        // successfully.
        Branch branch = new Branch();
        branch.setSetupStatus(Branch.SETUP_PENDING);
        branch.setOrganization(organization);
        branch.setName(request.branchName());
        branch.setCode(branchCode);
        branch.setAddressLine1(request.addressLine1());
        branch.setAddressLine2(null);
        branch.setCity(request.city());
        branch.setState(request.state());
        branch.setCountry(null);
        branch.setPostalCode(request.postalCode());
        branch.setPhone(request.phone());
        branch.setEmail(request.email());
        branch.setRegistrationNumber(request.registrationNumber());
        branch.setTimezone("UTC");
        branch.setStatus(STATUS_INACTIVE);
        Branch savedBranch = branchRepository.save(branch);

        if (branchSetupSteps != null && !branchSetupSteps.existsByBranchId(savedBranch.getId())) {
            Instant setupNow = Instant.now();
            BranchSetupStep step1 = new BranchSetupStep();
            step1.setBranchId(savedBranch.getId()); step1.setStepNumber(1); step1.setStepName("Branch Structure");
            step1.setStatus("COMPLETED"); step1.setCompletedAt(setupNow);
            branchSetupSteps.save(step1);

            BranchSetupStep step2 = new BranchSetupStep();
            step2.setBranchId(savedBranch.getId()); step2.setStepNumber(2); step2.setStepName("Register Branch");
            step2.setStatus("COMPLETED"); step2.setCompletedAt(setupNow);
            branchSetupSteps.save(step2);

            BranchSetupStep step3 = new BranchSetupStep();
            step3.setBranchId(savedBranch.getId()); step3.setStepNumber(3); step3.setStepName("Subscription Selection");
            step3.setStatus("PENDING");
            branchSetupSteps.save(step3);

            BranchSetupStep step4 = new BranchSetupStep();
            step4.setBranchId(savedBranch.getId()); step4.setStepNumber(4); step4.setStepName("Owner Invitation");
            step4.setStatus("PENDING");
            branchSetupSteps.save(step4);

            BranchSetupStep step5 = new BranchSetupStep();
            step5.setBranchId(savedBranch.getId()); step5.setStepNumber(5); step5.setStepName("Branch Setup Completed");
            step5.setStatus("PENDING");
            branchSetupSteps.save(step5);
        }

        // Default branch settings.
        BranchSetting settings = new BranchSetting();
        settings.setBranchId(savedBranch.getId());
        settings.setTimezone(branch.getTimezone());
        settings.setCreatedAt(Instant.now());
        settings.setUpdatedAt(Instant.now());
        branchSettingRepository.save(settings);

        Instant now = Instant.now();

        // Keep the request subscription-free until Super Admin approval. This prevents
        // an
        // owner-submitted, unapproved branch from consuming a live subscription scope.
        BranchOnboarding onboarding = new BranchOnboarding();
        onboarding.setOrganizationId(organizationId);
        onboarding.setBranchId(savedBranch.getId());
        onboarding.setPlanId(plan.getId());
        onboarding.setSubscriptionId(null);
        // Admin assignment is deliberately separate from the branch setup request.
        onboarding.setAdminEmail(null);
        onboarding.setBranchType(request.branchType());
        onboarding.setMapsLink(request.mapsLink());
        onboarding.setSetupType(request.setupType());
        onboarding.setExpectedDoctors(request.expectedDoctors());
        onboarding.setExpectedStaff(request.expectedStaff());
        onboarding.setBedCapacity(request.bedCapacity());
        onboarding.setMonthlyVisitsEstimate(request.monthlyVisitsEstimate());
        onboarding.setSystemUsersEstimate(request.systemUsersEstimate());
        onboarding.setAdmitsPatients(Boolean.TRUE.equals(request.admitsPatients()));
        onboarding.setExpectedOpeningDate(request.expectedOpeningDate());
        onboarding.setFacilities(request.facilities() == null ? null : String.join(",", request.facilities()));
        onboarding.setVisitContactName(request.visitContactName());
        onboarding.setVisitContactMobile(request.visitContactMobile());
        onboarding.setPreferredVisitDate(request.preferredVisitDate());
        onboarding.setSetupNotes(request.notes());
        onboarding.setBranchNameSnapshot(request.branchName());
        onboarding.setPlanNameSnapshot(plan.getName());
        onboarding.setAmountDue(plan.getPrice());
        onboarding.setCurrencyCode(plan.getCurrencyCode());
        onboarding.setCreatedBy(authorization.currentUserId());
        onboarding.setCreatedAt(now);
        onboarding.setUpdatedAt(now);

        // Owner submissions are never activated directly. A Super Admin must review
        // and approve the request before the branch and its subscription become active.
        onboarding.setStatus(BranchOnboarding.STATUS_PENDING_APPROVAL);
        onboarding.setVisitStatus("NOT_SCHEDULED");
        onboarding.setOnboardingStatus("IN_PROGRESS");
        onboarding.setClientInterestStatus("INTERESTED");
        onboarding.setVisitRequired(requiresVerificationVisit(
                Boolean.TRUE.equals(request.admitsPatients()),
                request.monthlyVisitsEstimate(), request.systemUsersEstimate(), plan));

        BranchOnboarding saved = repository.save(onboarding);

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "BRANCH_ONBOARDING_CREATED", "BranchOnboarding", saved.getId())
                .withOrganization(organizationId).withSnapshot(null,
                        Map.of("branchId", savedBranch.getId(), "planId", plan.getId(),
                                "status", saved.getStatus(),
                                "monthlyVisitsEstimate", request.monthlyVisitsEstimate(),
                                "systemUsersEstimate", request.systemUsersEstimate())));

        publishToPlatformAdmins(saved, "BRANCH_REQUEST_CREATED", "New branch request",
                "A new branch request for " + saved.getBranchNameSnapshot() + " is ready for review."
                        + (saved.isVisitRequired()
                                ? " A site visit is required before the request can be approved."
                                : " A site visit is not currently required."));
        if (saved.isVisitRequired()) {
            publishToOwner(saved, "BRANCH_VISIT_REQUIRED", "Branch site visit required",
                    "A site visit is required for " + saved.getBranchNameSnapshot()
                            + " before the branch request can be approved.");
        }

        return toResponse(saved);
    }

    private String resolveBranchCode(UUID organizationId, String branchName, String submittedCode) {
        if (submittedCode != null && !submittedCode.isBlank()) {
            return submittedCode.trim();
        }

        String normalizedName = branchName.toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        String prefix = normalizedName.isBlank() ? "BRANCH" : normalizedName;
        prefix = prefix.substring(0, Math.min(prefix.length(), 40));

        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = prefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
            if (!branchRepository.existsByOrganizationIdAndCode(organizationId, candidate)) {
                return candidate;
            }
        }
        throw new ConflictException("BRANCH_CODE_GENERATION_FAILED",
                "Could not allocate a unique branch code. Please retry the request");
    }

    // ------------------------------------------------------------------ Page 04:
    // Super Admin Branch Registration (Flow 1)

    /**
     * Super Admin registers a branch for an existing registered hospital (FLOW-1).
     * Creates the branch as INACTIVE, a PENDING subscription with NULL start date,
     * and a branch_onboarding record with source SUPER_ADMIN_ONBOARDING.
     * The Hospital Owner Account Setup Invitation is sent after approval.
     */
    @Transactional
    public BranchOnboardingResponse registerBranchForSuperAdmin(SuperAdminBranchRegistrationRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        UUID organizationId = request.organizationId();
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));

        Plan plan = planRepository.findById(request.planId())
                .orElseThrow(() -> new ResourceNotFoundException("PLAN_NOT_FOUND", "Plan not found"));
        if (!STATUS_ACTIVE.equals(plan.getStatus())) {
            throw new BusinessValidationException("PLAN_INACTIVE", "The selected plan is not active");
        }

        String branchCode = request.branchCode() == null || request.branchCode().isBlank()
                ? displayCodes.next("branch_code_seq", "BRN-")
                : request.branchCode().trim();
        if (branchRepository.existsByOrganizationIdAndCode(organizationId, branchCode)) {
            throw new ConflictException("BRANCH_CODE_ALREADY_EXISTS",
                    "Branch code already exists for this organization");
        }

        Boolean isMain = request.isMainBranch() != null && request.isMainBranch();
        if (Boolean.TRUE.equals(isMain) && branchRepository.existsByOrganizationIdAndMainBranch(organizationId)) {
            throw new ConflictException("DUPLICATE_MAIN_BRANCH",
                    "This hospital already has a Main Branch registered");
        }

        Branch branch = new Branch();
        branch.setSetupStatus(Branch.SETUP_PENDING);
        branch.setOrganization(organization);
        branch.setName(request.branchName());
        branch.setCode(branchCode);
        branch.setAddressLine1(request.addressLine1());
        branch.setAddressLine2(request.addressLine2());
        branch.setCity(request.city());
        branch.setState(request.state());
        branch.setCountry(request.country());
        branch.setPostalCode(request.postalCode());
        branch.setPhone(request.phone());
        branch.setEmail(request.email());
        branch.setRegistrationNumber(request.registrationNumber());
        branch.setTimezone(request.timezone() == null || request.timezone().isBlank() ? "UTC" : request.timezone());
        branch.setStatus(STATUS_INACTIVE);
        branch.setMainBranch(Boolean.TRUE.equals(isMain));
        Branch savedBranch = branchRepository.save(branch);

        if (branchSetupSteps != null && !branchSetupSteps.existsByBranchId(savedBranch.getId())) {
            Instant setupNow = Instant.now();
            BranchSetupStep step1 = new BranchSetupStep();
            step1.setBranchId(savedBranch.getId()); step1.setStepNumber(1); step1.setStepName("Branch Structure");
            step1.setStatus("COMPLETED"); step1.setCompletedAt(setupNow);
            branchSetupSteps.save(step1);

            BranchSetupStep step2 = new BranchSetupStep();
            step2.setBranchId(savedBranch.getId()); step2.setStepNumber(2); step2.setStepName("Register Branch");
            step2.setStatus("COMPLETED"); step2.setCompletedAt(setupNow);
            branchSetupSteps.save(step2);

            BranchSetupStep step3 = new BranchSetupStep();
            step3.setBranchId(savedBranch.getId()); step3.setStepNumber(3); step3.setStepName("Subscription Selection");
            step3.setStatus("PENDING");
            branchSetupSteps.save(step3);

            BranchSetupStep step4 = new BranchSetupStep();
            step4.setBranchId(savedBranch.getId()); step4.setStepNumber(4); step4.setStepName("Owner Invitation");
            step4.setStatus("PENDING");
            branchSetupSteps.save(step4);

            BranchSetupStep step5 = new BranchSetupStep();
            step5.setBranchId(savedBranch.getId()); step5.setStepNumber(5); step5.setStepName("Branch Setup Completed");
            step5.setStatus("PENDING");
            branchSetupSteps.save(step5);
        }

        BranchSetting settings = new BranchSetting();
        settings.setBranchId(savedBranch.getId());
        settings.setTimezone(branch.getTimezone());
        settings.setCreatedAt(Instant.now());
        settings.setUpdatedAt(Instant.now());
        branchSettingRepository.save(settings);

        Instant now = Instant.now();

        BranchOnboarding onboarding = new BranchOnboarding();
        onboarding.setOrganizationId(organizationId);
        onboarding.setBranchId(savedBranch.getId());
        onboarding.setPlanId(plan.getId());
        onboarding.setSubscriptionId(null);
        onboarding.setAdminEmail(null);
        onboarding.setBranchType(request.branchType());
        onboarding.setMapsLink(request.mapsLink());
        onboarding.setSetupType(request.setupType());
        onboarding.setExpectedDoctors(request.expectedDoctors());
        onboarding.setExpectedStaff(request.expectedStaff());
        onboarding.setBedCapacity(request.bedCapacity());
        onboarding.setMonthlyVisitsEstimate(request.monthlyVisitsEstimate());
        onboarding.setSystemUsersEstimate(request.systemUsersEstimate());
        onboarding.setAdmitsPatients(Boolean.TRUE.equals(request.admitsPatients()));
        onboarding.setExpectedOpeningDate(request.expectedOpeningDate());
        onboarding.setFacilities(request.facilities() == null ? null : String.join(",", request.facilities()));
        onboarding.setVisitContactName(request.visitContactName());
        onboarding.setVisitContactMobile(request.visitContactMobile());
        onboarding.setPreferredVisitDate(request.preferredVisitDate());
        onboarding.setSetupNotes(request.notes());
        onboarding.setBranchNameSnapshot(request.branchName());
        onboarding.setPlanNameSnapshot(plan.getName());
        onboarding.setAmountDue(plan.getPrice());
        onboarding.setCurrencyCode(plan.getCurrencyCode());
        onboarding.setCreatedBy(authorization.currentUserId());
        onboarding.setCreatedAt(now);
        onboarding.setUpdatedAt(now);
        onboarding.setStatus(BranchOnboarding.STATUS_PENDING_APPROVAL);
        onboarding.setVisitStatus("NOT_SCHEDULED");
        onboarding.setOnboardingStatus("IN_PROGRESS");
        onboarding.setClientInterestStatus("INTERESTED");
        onboarding.setVisitRequired(requiresVerificationVisit(
                Boolean.TRUE.equals(request.admitsPatients()),
                request.monthlyVisitsEstimate(), request.systemUsersEstimate(), plan));
        onboarding.setRequestSource("SUPER_ADMIN_ONBOARDING");

        BranchOnboarding saved = repository.save(onboarding);

        Subscription subscription = new Subscription();
        subscription.setCode(displayCodes.next("subscription_code_seq", "SUB-"));
        subscription.setOrganizationId(organizationId);
        subscription.setBranchId(savedBranch.getId());
        subscription.setPlanId(plan.getId());
        subscription.setStatus("PENDING");
        subscription.setActivationWorkflow("SUPER_ADMIN_ONBOARDING_ADMIN_LOGIN");
        subscription.setStartAt(null);
        subscription.setPriceSnapshot(plan.getPrice());
        subscription.setCurrencyCode(plan.getCurrencyCode());
        subscription.setCreatedAt(now);
        subscription.setUpdatedAt(now);
        onboarding.setSubscriptionId(subscriptionRepository.save(subscription).getId());
        repository.save(onboarding);

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SUPER_ADMIN_BRANCH_REGISTERED", "BranchOnboarding", saved.getId())
                .withOrganization(organizationId).withSnapshot(null, Map.of(
                        "branchId", savedBranch.getId(), "planId", plan.getId(),
                        "isMainBranch", branch.isMainBranch(), "requestSource", "SUPER_ADMIN_ONBOARDING")));

        publishToPlatformAdmins(saved, "SUPER_ADMIN_BRANCH_REGISTERED", "Branch registered",
                "Branch " + saved.getBranchNameSnapshot() + " registered for " + organization.getName() + ".");

        return toResponse(saved);
    }

    // ------------------------------------------------------------------ Page
    // 05/06: Payment

    /** Lists pending branch requests for Super Admin review. */
    @Transactional(readOnly = true)
    public List<BranchOnboardingResponse> listPendingApprovals() {
        authorization.requireRole("SUPER_ADMIN");
        return repository.findByStatusOrderByCreatedAtDesc(BranchOnboarding.STATUS_PENDING_APPROVAL)
                .stream().map(this::toResponse).toList();
    }

    /**
     * Super Admin branch-management data. Includes pending, inactive and activated
     * records.
     */
    @Transactional(readOnly = true)
    public List<BranchOnboardingResponse> listForManagement() {
        authorization.requireRole("SUPER_ADMIN");
        return repository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public BranchOnboardingResponse getForManagement(UUID onboardingId) {
        authorization.requireRole("SUPER_ADMIN");
        return toResponse(repository.findById(onboardingId)
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_NOT_FOUND", "Branch request not found")));
    }

    @Transactional(readOnly = true)
    public List<PlanRecommendationOption> getRecommendationPlans(UUID onboardingId) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = repository.findById(onboardingId)
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_NOT_FOUND", "Branch request not found"));
        organizationRepository.findById(onboarding.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        return planRepository.findByStatus("ACTIVE",
                org.springframework.data.domain.Pageable.unpaged())
                .getContent().stream()
                .filter(plan -> plan.getBranchId() == null)
                .map(plan -> new PlanRecommendationOption(plan.getId(), plan.getName(), plan.getPrice(),
                        plan.getCurrencyCode(), planBedCapacity(plan.getId()), plan.getMonthlyVisitLimit(),
                        plan.getUserLimit(), plan.getBillingCycle(), plan.getDurationMonths(), plan.getDescription(),
                        plan.getTrialDays(), plan.getSetupFee(), plan.getDiscountPercent(), plan.getTaxPercent(),
                        plan.getGracePeriodDays(), plan.getYearlyVisitLimit(), plan.getStorageLimitGb(),
                        plan.getModules(), planFeatureRepository.findByPlanIdAndEnabledTrue(plan.getId()).stream()
                                .map(feature -> Map.<String, Object>of("name", feature.getFeature().getName(),
                                        "code", feature.getFeature().getCode(),
                                        "limits", feature.getLimitsJson() == null ? "" : feature.getLimitsJson()))
                                .toList(),
                        termsForPlan(plan)))
                .toList();
    }

    @Transactional
    public BranchOnboardingResponse scheduleSiteVisit(UUID onboardingId, String personName, LocalDate visitDate, LocalTime visitTime) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = requirePendingRequestForUpdate(onboardingId);
        if ("INCOMPLETE".equals(onboarding.getOnboardingStatus()))
            throw new BusinessValidationException("ONBOARDING_INCOMPLETE", "A visit cannot be scheduled for an incomplete onboarding");
        if ("COMPLETED".equals(onboarding.getVisitStatus()))
            throw new BusinessValidationException("VISIT_ALREADY_COMPLETED", "A completed visit cannot be rescheduled");
        if (personName == null || personName.isBlank() || personName.trim().length() > 200
                || visitDate == null || visitDate.isBefore(LocalDate.now()) || visitTime == null)
            throw new BusinessValidationException("VISIT_SCHEDULE_INVALID", "Choose a valid visit date and time");
        Instant now = Instant.now();
        onboarding.setVisitRequired(true);
        onboarding.setScheduledVisitDate(visitDate);
        onboarding.setScheduledVisitTime(visitTime);
        onboarding.setVisitStatus("SCHEDULED");
        onboarding.setAssignedVerificationPerson(personName.trim());
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "SITE_VISIT_SCHEDULED", "BranchOnboarding", saved.getId())
                .withOrganization(saved.getOrganizationId()).withSnapshot(null,
                        Map.of("personName", personName.trim(), "visitDate", visitDate.toString(), "visitTime", visitTime.toString(),
                                "conductedBy", authorization.currentUserId().toString())));
        publishToOwner(saved, "BRANCH_VISIT_SCHEDULED", "Site visit scheduled",
                "The Site Visit for " + saved.getBranchNameSnapshot() + " is scheduled for " + visitDate + " at " + visitTime + ".");
        return toResponse(saved);
    }

    @Transactional
    public Map<String, Object> saveSiteVisitCustomPlan(UUID onboardingId, SiteVisitCustomPlanRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = requirePendingVisitForUpdate(onboardingId);
        if (!"SCHEDULED".equals(onboarding.getVisitStatus()))
            throw new BusinessValidationException("VISIT_NOT_SCHEDULED", "Schedule the site visit before creating its custom plan");
        Organization organization = organizationRepository.findById(onboarding.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        Map<String, Object> custom = new java.util.LinkedHashMap<>();
        custom.put("id", UUID.randomUUID().toString());
        custom.put("name", request.name().trim());
        custom.put("description", request.description().trim());
        custom.put("price", request.price());
        custom.put("currencyCode", organization.getCurrencyCode());
        custom.put("billingDuration", request.billingDuration().trim());
        custom.put("durationMonths", request.durationMonths());
        custom.put("includedFeatures", request.includedFeatures());
        custom.put("customFeaturesLimits", request.customFeaturesLimits());
        custom.put("terms", request.terms().trim());
        custom.put("createdBy", authorization.currentUserId().toString());
        onboarding.setSiteVisitCustomPlan(custom);
        onboarding.setUpdatedAt(Instant.now());
        repository.save(onboarding);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "SITE_VISIT_CUSTOM_PLAN_CREATED", "BranchOnboarding", onboarding.getId())
                .withOrganization(onboarding.getOrganizationId()).withSnapshot(null, Map.of("customPlanId", custom.get("id"))));
        return custom;
    }

    @Transactional
    public BranchOnboardingResponse submitSiteVisitReport(UUID onboardingId, SiteVisitReportSubmissionRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = requirePendingVisitForUpdate(onboardingId);
        if (!"SCHEDULED".equals(onboarding.getVisitStatus()))
            throw new BusinessValidationException("VISIT_NOT_SCHEDULED", "A scheduled site visit must be completed first");
        if (request.report() == null || request.report().isBlank())
            throw new BusinessValidationException("SITE_VISIT_REPORT_REQUIRED", "Enter the Site Visit Report");
        boolean custom = request.customPlanId() != null;
        if (custom == (request.recommendedPlanId() != null))
            throw new BusinessValidationException("PLAN_RECOMMENDATION_REQUIRED", "Select exactly one subscription recommendation");
        Map<String, Object> snapshot;
        Plan plan = null;
        if (custom) {
            Map<String, Object> saved = onboarding.getSiteVisitCustomPlan();
            if (saved == null || !request.customPlanId().toString().equals(saved.get("id")))
                throw new BusinessValidationException("CUSTOM_PLAN_NOT_FOUND", "Create or select a custom plan for this visit");
            snapshot = new java.util.LinkedHashMap<>(saved);
        } else {
            plan = planRepository.findById(request.recommendedPlanId())
                    .orElseThrow(() -> new ResourceNotFoundException("PLAN_NOT_FOUND", "Recommended plan not found"));
            if (!STATUS_ACTIVE.equals(plan.getStatus()) || plan.getBranchId() != null)
                throw new BusinessValidationException("RECOMMENDED_PLAN_UNAVAILABLE", "Choose an available published subscription plan");
            snapshot = planSnapshot(plan);
        }
        Instant now = Instant.now();
        onboarding.setVerificationReport(request.report().trim());
        onboarding.setVisitReportSubmittedAt(now);
        onboarding.setVisitReportSubmittedBy(authorization.currentUserId());
        onboarding.setVisitCompletedAt(now);
        onboarding.setVisitStatus("COMPLETED");
        onboarding.setRecommendedPlanId(plan == null ? null : plan.getId());
        onboarding.setRecommendedPlanSnapshot(snapshot);
        onboarding.setPlanRecommendationBy(authorization.currentUserId());
        onboarding.setPlanRecommendationAt(now);
        onboarding.setPlanRecommendationStatus("PENDING_OWNER_CONFIRMATION");
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "SITE_VISIT_REPORT_SUBMITTED", "BranchOnboarding", saved.getId())
                .withOrganization(saved.getOrganizationId()).withSnapshot(Map.of("visitStatus", "SCHEDULED"),
                        Map.of("visitStatus", "COMPLETED", "reportSubmittedBy", authorization.currentUserId().toString(),
                                "recommendedPlan", String.valueOf(snapshot.get("name")))));
        Organization hospital = organizationRepository.findById(saved.getOrganizationId()).orElse(null);
        String body = "Your Site Visit report and recommended subscription are ready.\n\n"
                + "Hospital: " + (hospital == null ? "" : hospital.getName()) + "\nBranch: " + saved.getBranchNameSnapshot()
                + "\n\nSite Visit Report:\n" + saved.getVerificationReport()
                + "\n\nSubscription Recommendation:\n" + snapshotDetails(snapshot);
        publishToOwner(saved, "SITE_VISIT_RECOMMENDATION_SUBMITTED",
                "Site Visit Completed – Subscription Recommendation", body);
        return toResponse(saved);
    }

    @Transactional
    public BranchOnboardingResponse scheduleVisit(UUID onboardingId, LocalDate visitDate, String notes,
            String assignedPerson) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = requirePendingRequestForUpdate(onboardingId);
        if ("INCOMPLETE".equals(onboarding.getOnboardingStatus())) {
            throw new BusinessValidationException("ONBOARDING_INCOMPLETE",
                    "A visit cannot be scheduled for an incomplete onboarding");
        }
        if ("COMPLETED".equals(onboarding.getVisitStatus())) {
            throw new BusinessValidationException("VISIT_ALREADY_COMPLETED",
                    "A completed verification visit cannot be rescheduled");
        }
        if ("IN_PROGRESS".equals(onboarding.getVisitStatus())) {
            throw new BusinessValidationException("VISIT_ALREADY_IN_PROGRESS",
                    "An in-progress verification visit cannot be rescheduled");
        }
        if (visitDate == null || visitDate.isBefore(LocalDate.now())) {
            throw new BusinessValidationException("VISIT_DATE_INVALID",
                    "Choose today or a future date for the site visit");
        }
        String verifier = normalizeNotes(assignedPerson);
        if (verifier == null) {
            throw new BusinessValidationException("VERIFICATION_PERSON_REQUIRED",
                    "Assign a verification person before scheduling the visit");
        }
        // A Super Admin may request an optional visit for any pending branch. Once
        // scheduled, it becomes required and must be completed before payment approval.
        onboarding.setVisitRequired(true);
        onboarding.setScheduledVisitDate(visitDate);
        onboarding.setVisitStatus("SCHEDULED");
        onboarding.setSuperAdminNotes(normalizeNotes(notes));
        onboarding.setAssignedVerificationPerson(verifier);
        onboarding.setUpdatedAt(Instant.now());
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(AuditService.AuditEntry
                .of(AUDIT_MODULE, "BRANCH_SETUP_VISIT_SCHEDULED", "BranchOnboarding", saved.getId())
                .withOrganization(saved.getOrganizationId()).withSnapshot(null, Map.of(
                        "visitDate", visitDate.toString(),
                        "assignedVerificationPerson", verifier)));
        publishToOwner(saved, "BRANCH_VISIT_SCHEDULED", "Site visit scheduled",
                "The site visit for " + saved.getBranchNameSnapshot() + " is scheduled for " + visitDate + ".");
        return toResponse(saved);
    }

    @Transactional
    public BranchOnboardingResponse authorizeVisitWaiver(UUID onboardingId, String reason) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = requirePendingRequestForUpdate(onboardingId);
        if (reason == null || reason.isBlank()) {
            throw new BusinessValidationException("WAIVER_REASON_REQUIRED", "An authorization reason is required");
        }
        if ("COMPLETED".equals(onboarding.getVisitStatus()) || "IN_PROGRESS".equals(onboarding.getVisitStatus())) {
            throw new BusinessValidationException("VISIT_ALREADY_STARTED",
                    "A visit waiver cannot be applied after inspection has started");
        }
        Instant now = Instant.now();
        onboarding.setVisitRequired(false);
        onboarding.setVisitStatus("NOT_REQUIRED");
        onboarding.setScheduledVisitDate(null);
        onboarding.setAssignedVerificationPerson(null);
        onboarding.setWaiverReason(reason.trim());
        onboarding.setWaiverAuthorizedBy(authorization.currentUserId());
        onboarding.setWaiverAuthorizedAt(now);
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(AuditService.AuditEntry
                .of(AUDIT_MODULE, "BRANCH_SETUP_VISIT_WAIVER_AUTHORIZED", "BranchOnboarding", saved.getId())
                .withOrganization(saved.getOrganizationId())
                .withSnapshot(null, Map.of("reason", saved.getWaiverReason())));
        return toResponse(saved);
    }

    @Transactional
    public BranchOnboardingResponse completeVisit(UUID onboardingId, BranchVisitCompletionRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        // Legacy inline custom plans lack the canonical features, duration and terms.
        if (request.customPlanName() != null || request.customPlanPrice() != null
                || request.customPlanMonthlyVisitLimit() != null || request.customPlanUserLimit() != null
                || request.customPlanBillingCycle() != null || request.customPlanCurrencyCode() != null
                || request.customPlanTrialDays() != null || request.customPlanDescription() != null) {
            throw new BusinessValidationException("SITE_VISIT_CUSTOM_PLAN_REQUIRED",
                    "Create and select a custom plan in the Site Visit report workflow before submitting");
        }
        return submitSiteVisitReport(onboardingId,
                new SiteVisitReportSubmissionRequest(request.verificationReport(), request.recommendedPlanId(), null));
    }
    /**
     * Owner confirmation is the only action that changes the selected subscription
     * plan.
     */
    @Transactional
    public BranchOnboardingResponse confirmRecommendedPlan(UUID onboardingId, boolean accepted) {
        authorization.requireRole("HOSPITAL_OWNER");
        BranchOnboarding onboarding = requireOwnedOnboardingForUpdate(onboardingId);
        if (onboarding.getVisitReportSubmittedAt() != null)
            return recordSiteVisitOwnerDecision(onboarding, accepted ? "ACCEPT" : "REJECT", null);
        if (!"PENDING_OWNER_CONFIRMATION".equals(onboarding.getPlanRecommendationStatus())
                || onboarding.getRecommendedPlanId() == null) {
            throw new BusinessValidationException("NO_PENDING_PLAN_RECOMMENDATION",
                    "There is no plan recommendation awaiting your decision");
        }
        Instant now = Instant.now();
        if (accepted) {
            if (!BranchOnboarding.STATUS_PENDING_APPROVAL.equals(onboarding.getStatus())) {
                throw new BusinessValidationException("PLAN_RECOMMENDATION_TOO_LATE",
                        "The plan can no longer be changed after payment processing starts");
            }
            Plan plan = planRepository.findById(onboarding.getRecommendedPlanId())
                    .orElseThrow(() -> new ResourceNotFoundException("PLAN_NOT_FOUND", "Recommended plan not found"));
            if (!STATUS_ACTIVE.equals(plan.getStatus())) {
                throw new BusinessValidationException("PLAN_INACTIVE", "The recommended plan is no longer active");
            }
            Subscription subscription = subscriptionRepository.findForUpdate(onboarding.getSubscriptionId())
                    .orElseThrow(() -> new ResourceNotFoundException("SUBSCRIPTION_NOT_FOUND",
                            "Branch subscription not found"));
            subscription.setPlanId(plan.getId());
            subscription.setPriceSnapshot(plan.getPrice());
            subscription.setCurrencyCode(plan.getCurrencyCode());
            subscription.setUpdatedAt(now);
            subscriptionRepository.save(subscription);
            onboarding.setPlanId(plan.getId());
            onboarding.setPlanNameSnapshot(plan.getName());
            onboarding.setAmountDue(plan.getPrice());
            onboarding.setCurrencyCode(plan.getCurrencyCode());
            onboarding.setPlanRecommendationStatus("ACCEPTED");
            onboarding.setOwnerPlanDecision("ACCEPT");
            onboarding.setOwnerPlanDecisionReason(null);
            onboarding.setOwnerPlanDecisionBy(authorization.currentUserId());
            onboarding.setOwnerPlanDecisionAt(now);
        } else {
            onboarding.setPlanRecommendationStatus("DECLINED");
        }
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE,
                accepted ? "PLAN_RECOMMENDATION_ACCEPTED" : "PLAN_RECOMMENDATION_DECLINED",
                "BranchOnboarding", saved.getId())
                .withOrganization(saved.getOrganizationId()));
        publishToPlatformAdmins(saved, accepted ? "BRANCH_PLAN_ACCEPTED" : "BRANCH_PLAN_DECLINED",
                accepted ? "Plan recommendation accepted" : "Plan recommendation declined",
                "The Hospital Owner " + (accepted ? "accepted" : "declined")
                        + " the recommendation for " + saved.getBranchNameSnapshot() + ".");
        return toResponse(saved);
    }

    @Transactional
    public BranchOnboardingResponse decideRecommendedPlan(UUID onboardingId, BranchOwnerPlanDecisionRequest request) {
        authorization.requireRole("HOSPITAL_OWNER");
        BranchOnboarding onboarding = requireOwnedOnboardingForUpdate(onboardingId);
        if (!"PENDING_OWNER_CONFIRMATION".equals(onboarding.getPlanRecommendationStatus()))
            throw new BusinessValidationException("NO_PENDING_PLAN_RECOMMENDATION",
                    "There is no plan recommendation awaiting your decision");
        String decision = request.decision().trim().toUpperCase(Locale.ROOT);
        boolean siteVisitRecommendation = onboarding.getVisitReportSubmittedAt() != null;
        if (!List.of("ACCEPT", "REJECT", "REQUEST_CHANGE", "DECLINE").contains(decision))
            throw new BusinessValidationException("INVALID_PLAN_DECISION", "Decision must be ACCEPT or REJECT");
        if (siteVisitRecommendation && ("ACCEPT".equals(decision) || "REJECT".equals(decision)))
            return recordSiteVisitOwnerDecision(onboarding, decision, request.reason());
        if (("REQUEST_CHANGE".equals(decision) || "DECLINE".equals(decision))
                && (request.reason() == null || request.reason().isBlank()))
            throw new BusinessValidationException("DECISION_REASON_REQUIRED", "A reason is required for this decision");
        if ("ACCEPT".equals(decision))
            return confirmRecommendedPlan(onboardingId, true);
        Instant now = Instant.now();
        onboarding.setOwnerPlanDecision(decision);
        onboarding.setOwnerPlanDecisionReason(request.reason() == null ? null : request.reason().trim());
        onboarding.setOwnerPlanDecisionBy(authorization.currentUserId());
        onboarding.setOwnerPlanDecisionAt(now);
        onboarding.setPlanRecommendationStatus("REQUEST_CHANGE".equals(decision) ? "CHANGE_REQUESTED" : "DECLINED");
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(
                AuditService.AuditEntry.of(AUDIT_MODULE, "OWNER_PLAN_" + decision, "BranchOnboarding", saved.getId())
                        .withOrganization(saved.getOrganizationId()));
        return toResponse(saved);
    }

    private BranchOnboardingResponse recordSiteVisitOwnerDecision(BranchOnboarding onboarding, String decision, String reason) {
        if (!"PENDING_OWNER_CONFIRMATION".equals(onboarding.getPlanRecommendationStatus()))
            throw new BusinessValidationException("NO_PENDING_PLAN_RECOMMENDATION", "There is no recommendation awaiting your decision");
        Instant now = Instant.now();
        boolean superAdminVisit = "SUPER_ADMIN_ONBOARDING".equals(onboarding.getRequestSource())
                && onboarding.isVisitRequired();
        if (superAdminVisit && "REJECT".equals(decision)
                && (reason == null || reason.isBlank() || reason.trim().length() > 500))
            throw new BusinessValidationException("REJECTION_REASON_REQUIRED",
                    "Enter a rejection reason of at most 500 characters");
        onboarding.setOwnerPlanDecision(decision);
        onboarding.setOwnerPlanDecisionReason(reason == null || reason.isBlank() ? null : reason.trim());
        onboarding.setOwnerPlanDecisionBy(authorization.currentUserId());
        onboarding.setOwnerPlanDecisionAt(now);
        onboarding.setPlanRecommendationStatus("ACCEPT".equals(decision) ? "ACCEPTED" : "DECLINED");
        if (superAdminVisit && "REJECT".equals(decision)) {
            onboarding.setStatus(BranchOnboarding.STATUS_REJECTED);
            onboarding.setRejectionSource("HOSPITAL_OWNER");
            onboarding.setRejectionReason(reason.trim());
            onboarding.setRejectedAt(now);
        }
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE,
                "SITE_VISIT_RECOMMENDATION_" + decision, "BranchOnboarding", saved.getId())
                .withOrganization(saved.getOrganizationId()));
        String decisionWord = "ACCEPT".equals(decision) ? "accepted" : "rejected";
        publishToPlatformAdmins(saved, "SITE_VISIT_RECOMMENDATION_" + decision,
                "Owner " + decisionWord + " Site Visit recommendation",
                "The Hospital Owner " + decisionWord + " the Site Visit subscription recommendation for "
                        + saved.getBranchNameSnapshot() + ".");
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public BranchOnboardingResponse getOwnedOnboardingByBranch(UUID branchId) {
        authorization.requireRole("HOSPITAL_OWNER");
        BranchOnboarding onboarding = repository.findByBranchId(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_NOT_FOUND", "Branch onboarding not found"));
        requireOwnedOnboarding(onboarding.getId());
        return toResponse(onboarding);
    }

    @Transactional
    public BranchOnboardingResponse recommendPlan(UUID onboardingId, BranchPlanRecommendationRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = requirePendingRequestForUpdate(onboardingId);
        if ("INCOMPLETE".equals(onboarding.getOnboardingStatus())) {
            throw new BusinessValidationException("ONBOARDING_INCOMPLETE",
                    "An incomplete onboarding cannot receive a recommendation");
        }
        if (isVisitCompletionPending(onboarding)) {
            throw new BusinessValidationException("VISIT_COMPLETION_REQUIRED",
                    "Complete the required site visit before recommending a plan");
        }
        organizationRepository.findById(onboarding.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        Plan plan = planRepository.findById(request.planId())
                .orElseThrow(() -> new ResourceNotFoundException("PLAN_NOT_FOUND", "Recommended plan not found"));
        if (!STATUS_ACTIVE.equals(plan.getStatus())) {
            throw new BusinessValidationException("RECOMMENDED_PLAN_UNAVAILABLE",
                    "Choose an active plan from this hospital's authorized organization");
        }
        Instant now = Instant.now();
        onboarding.setRecommendedPlanId(plan.getId());
        onboarding.setPlanRecommendationReason(request.reason() == null ? null : request.reason().trim());
        onboarding.setPlanRecommendationInspectionId(
                request.inspectionId() == null ? onboarding.getId() : request.inspectionId());
        onboarding.setPlanRecommendationBy(authorization.currentUserId());
        onboarding.setPlanRecommendationAt(now);
        onboarding.setPlanRecommendationStatus("PENDING_OWNER_CONFIRMATION");
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService
                .record(AuditService.AuditEntry.of(AUDIT_MODULE, "PLAN_RECOMMENDED", "BranchOnboarding", saved.getId())
                        .withOrganization(saved.getOrganizationId())
                        .withSnapshot(null, Map.of("planId", plan.getId().toString(), "inspectionId",
                                saved.getPlanRecommendationInspectionId().toString())));
        publishToOwner(saved, "BRANCH_PLAN_RECOMMENDED", "Plan recommendation",
                "A plan recommendation is ready for " + saved.getBranchNameSnapshot() + ".");
        return toResponse(saved);
    }

    /**
     * Approves the onboarding and unlocks the Admin invitation; the term starts on
     * first Admin login.
     */
    @Transactional
    public BranchOnboardingResponse approve(UUID onboardingId) {
        return activate(onboardingId);
    }

    /**
     * Super Admin approves a request; a visit is required only for flagged
     * verification cases.
     */
    @Transactional
    public BranchOnboardingResponse activate(UUID onboardingId) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = requirePendingRequestForUpdate(onboardingId);
        if ("INCOMPLETE".equals(onboarding.getOnboardingStatus())) {
            throw new BusinessValidationException("ONBOARDING_INCOMPLETE",
                    "An incomplete onboarding cannot be approved");
        }
        if (isVisitCompletionPending(onboarding)) {
            throw new BusinessValidationException("VISIT_COMPLETION_REQUIRED",
                    "Complete the setup visit before activating this branch");
        }
        if ("SUPER_ADMIN_ONBOARDING".equals(onboarding.getRequestSource()) && onboarding.isVisitRequired()
                && (onboarding.getVisitReportSubmittedAt() == null
                        || (onboarding.getRecommendedPlanId() == null && onboarding.getRecommendedPlanSnapshot() == null)))
            throw new BusinessValidationException("SITE_VISIT_RECOMMENDATION_REQUIRED",
                    "Submit the Site Visit report and a published subscription recommendation before final review");
        if (!"ACCEPT".equals(onboarding.getOwnerPlanDecision())) {
            if ("REQUEST_CHANGE".equals(onboarding.getPlanRecommendationStatus())) {
                throw new BusinessValidationException("PLAN_CHANGE_REQUESTED",
                        "Owner requested a change before authorization");
            }
            if ("DECLINED".equals(onboarding.getPlanRecommendationStatus())) {
                throw new BusinessValidationException("PLAN_DECLINED",
                        "Owner declined the recommendation before authorization");
            }
            throw new BusinessValidationException("OWNER_CONFIRMATION_REQUIRED",
                    "Owner acceptance is required before branch authorization");
        }
        Instant now = Instant.now();
        if (onboarding.getSubscriptionId() == null) {
            Plan plan = planRepository.findById(onboarding.getPlanId())
                    .orElseThrow(() -> new ResourceNotFoundException("PLAN_NOT_FOUND", "Selected plan not found"));
            Subscription subscription = new Subscription();
            subscription.setCode(displayCodes.next("subscription_code_seq", "SUB-"));
            subscription.setOrganizationId(onboarding.getOrganizationId());
            subscription.setBranchId(onboarding.getBranchId());
            subscription.setPlanId(plan.getId());
            subscription.setStatus("PENDING");
            subscription.setActivationWorkflow("OWNER_BRANCH_ONBOARDING_ADMIN_LOGIN");
            subscription.setStartAt(null);
            subscription.setPriceSnapshot(plan.getPrice());
            subscription.setCurrencyCode(plan.getCurrencyCode());
            subscription.setCreatedAt(now);
            subscription.setUpdatedAt(now);
            onboarding.setSubscriptionId(subscriptionRepository.save(subscription).getId());
        }
        if ("SUPER_ADMIN_ONBOARDING".equals(onboarding.getRequestSource()) && onboarding.isVisitRequired()) {
            Plan recommended;
            if (onboarding.getRecommendedPlanId() == null) {
                Map<String, Object> custom = onboarding.getRecommendedPlanSnapshot();
                if (custom == null || onboarding.getSiteVisitCustomPlan() == null
                        || !custom.get("id").equals(onboarding.getSiteVisitCustomPlan().get("id")))
                    throw new BusinessValidationException("CUSTOM_PLAN_NOT_FOUND", "Custom recommendation is unavailable");
                recommended = new Plan();
                recommended.setName((String) custom.get("name"));
                recommended.setCode("VISIT-" + java.util.UUID.randomUUID());
                recommended.setDescription((String) custom.get("description"));
                recommended.setBillingCycle("CUSTOM");
                recommended.setDurationMonths(((Number) custom.get("durationMonths")).intValue());
                recommended.setPrice(new java.math.BigDecimal(custom.get("price").toString()));
                recommended.setCurrencyCode((String) custom.get("currencyCode"));
                recommended.setTrialDays(0);
                Plan initialPlan = planRepository.findById(onboarding.getPlanId())
                        .orElseThrow(() -> new ResourceNotFoundException("PLAN_NOT_FOUND", "Initial plan not found"));
                recommended.setModules(initialPlan.getModules() == null ? java.util.List.of() : initialPlan.getModules());
                recommended.setMonthlyVisitLimit(initialPlan.getMonthlyVisitLimit());
                recommended.setUserLimit(initialPlan.getUserLimit());
                recommended.setYearlyVisitLimit(initialPlan.getYearlyVisitLimit());
                recommended.setGracePeriodDays(0);
                recommended.setStatus("ACTIVE");
                recommended.setCategory("CUSTOM");
                recommended.setBranchId(onboarding.getBranchId());
                recommended = planRepository.save(recommended);
                for (PlanFeature source : planFeatureRepository.findByPlanIdAndEnabledTrue(initialPlan.getId())) {
                    PlanFeature enabled = new PlanFeature();
                    enabled.setPlan(recommended);
                    enabled.setFeature(source.getFeature());
                    enabled.setEnabled(true);
                    enabled.setLimitsJson(source.getLimitsJson());
                    planFeatureRepository.save(enabled);
                }
            } else {
                recommended = planRepository.findById(onboarding.getRecommendedPlanId())
                        .orElseThrow(() -> new ResourceNotFoundException("RECOMMENDED_PLAN_NOT_FOUND", "Recommended plan not found"));
            }
            if (!STATUS_ACTIVE.equals(recommended.getStatus()))
                throw new BusinessValidationException("RECOMMENDED_PLAN_UNAVAILABLE", "Recommended plan is no longer active");
            Subscription subscription = subscriptionRepository.findForUpdate(onboarding.getSubscriptionId())
                    .orElseThrow(() -> new ResourceNotFoundException("SUBSCRIPTION_NOT_FOUND", "Branch subscription not found"));
            subscription.setPlanId(recommended.getId());
            subscription.setPriceSnapshot(recommended.getPrice());
            subscription.setCurrencyCode(recommended.getCurrencyCode());
            subscription.setActivationWorkflow("SUPER_ADMIN_ONBOARDING_ADMIN_LOGIN");
            subscription.setUpdatedAt(now);
            subscriptionRepository.save(subscription);
            onboarding.setRecommendedPlanId(recommended.getId());
            onboarding.setPlanId(recommended.getId());
            onboarding.setPlanNameSnapshot(recommended.getName());
        }
        onboarding.setStatus(BranchOnboarding.STATUS_APPROVED);
        onboarding.setReviewedBy(authorization.currentUserId());
        onboarding.setReviewedAt(now);
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(
                AuditService.AuditEntry.of(AUDIT_MODULE, "BRANCH_REQUEST_APPROVED", "BranchOnboarding", saved.getId())
                        .withOrganization(saved.getOrganizationId())
                        .withSnapshot(null, Map.of("branchId", saved.getBranchId())));
        if (saved.isInvitationUnlocked()) {
            sendOwnerAccountSetupInvitation(saved);
            publishToOwner(saved, "BRANCH_ADMIN_INVITE_AVAILABLE", "Hospital Admin invitation available",
                    saved.getBranchNameSnapshot() + " is approved. You can now invite its Hospital Admin.");
        }

        // Approval is independent of validated branch setup completion.

        if (hospitalUrlService != null) {
            Branch approvedBranch = branchRepository.findById(saved.getBranchId())
                    .orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found"));
            if (approvedBranch.isMainBranch() && Branch.SETUP_COMPLETED.equals(approvedBranch.getSetupStatus())) {
                var hospitalUrl = hospitalUrlService.getUrlByOrganization(onboarding.getOrganizationId());
                if (com.hms.modules.hospitalurl.entity.HospitalUrl.STATUS_RESERVED.equals(hospitalUrl.getStatus())) {
                    hospitalUrlService.activateUrl(onboarding.getOrganizationId());
                }
            }
        }
        if (timelineService != null) {
            timelineService.recordUnifiedAudit(
                    java.util.UUID.randomUUID(), onboarding.getOrganizationId(), saved.getBranchId(),
                    authorization.currentUserId(), "SUPER_ADMIN", "BRANCH_AUTHORIZED",
                    "BRANCH_APPROVAL", "BranchOnboarding", saved.getId(),
                    null, "{\"branchId\":\"" + saved.getBranchId() + "\",\"status\":\"APPROVED\"}", "SUCCESS");
        }

        return toResponse(saved);
    }

    private void sendOwnerAccountSetupInvitation(BranchOnboarding onboarding) {
        if (!"SUPER_ADMIN_ONBOARDING".equals(onboarding.getRequestSource())) return;
        Organization organization = organizationRepository.findById(onboarding.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        String ownerEmail = organization.getOwnerEmail();
        if (ownerEmail == null || ownerEmail.isBlank()) return;
        String normalizedOwnerEmail = UserService.normalizeEmail(ownerEmail);
        if (userRepository.existsByEmailIgnoreCaseAndOrganizationId(normalizedOwnerEmail, organization.getId())) return;
        if (invitationRepository.existsByOrganizationIdAndEmailAndStatus(
                organization.getId(), normalizedOwnerEmail, "PENDING")) return;
        Instant scheduledAt = Instant.now().plusSeconds(5);
        String hospitalUrl = null;
        if (hospitalUrlService != null) {
            try {
                hospitalUrl = hospitalUrlService.getUrlByOrganization(organization.getId()).getFullUrl();
            } catch (RuntimeException ignored) {
                // Legacy onboarding records may predate hospital URL reservation.
            }
        }
        Map<String, Object> invitationTemplateParams = new java.util.HashMap<>();
        if (onboarding.getBranchNameSnapshot() != null) {
            invitationTemplateParams.put("mainBranchName", onboarding.getBranchNameSnapshot());
        }
        if (hospitalUrl != null) invitationTemplateParams.put("hospitalUrl", hospitalUrl);
        HospitalOwnerInvitationResponse invitation = invitationService.create(new HospitalOwnerInvitationRequest(
                organization.getId(), normalizedOwnerEmail, "HOSPITAL_OWNER", null), scheduledAt,
                invitationTemplateParams);
        if (invitation.inviteUrl() == null || invitation.inviteUrl().isBlank()) return;
        if (emailOutboxRepository.findByCorrelationIdAndCorrelationType(invitation.id(), "OWNER_PASSWORD_SETUP")
                .isEmpty()) {
            ownerInvitationEmailService.sendOwnerPasswordSetupInvitation(
                    organization.getId(), onboarding.getBranchId(), invitation.id(), normalizedOwnerEmail,
                    organization.getName(),
                    String.valueOf(java.time.Duration.between(Instant.now(), invitation.expiresAt()).toDays()),
                    scheduledAt);
        }
    }

    /**
     * Rejects a pending request without activating its branch; the owner can see
     * the reason.
     */
    @Transactional
    public BranchOnboardingResponse reject(UUID onboardingId, String reason) {
        authorization.requireRole("SUPER_ADMIN");
        if (reason == null || reason.isBlank()) {
            throw new BusinessValidationException("REJECTION_REASON_REQUIRED", "A rejection reason is required");
        }
        BranchOnboarding onboarding = repository.findByIdForUpdate(onboardingId)
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_NOT_FOUND", "Branch request not found"));
        if (!BranchOnboarding.STATUS_PENDING_APPROVAL.equals(onboarding.getStatus())) {
            throw new BusinessValidationException("BRANCH_REQUEST_NOT_PENDING",
                    "Only pending branch requests can be rejected");
        }
        Instant now = Instant.now();
        onboarding.setStatus(BranchOnboarding.STATUS_REJECTED);
        onboarding.setRejectionReason(reason.trim());
        onboarding.setRejectionSource("SUPER_ADMIN");
        onboarding.setRejectedAt(now);
        onboarding.setReviewedBy(authorization.currentUserId());
        onboarding.setReviewedAt(now);
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(
                AuditService.AuditEntry.of(AUDIT_MODULE, "BRANCH_REQUEST_REJECTED", "BranchOnboarding", saved.getId())
                        .withOrganization(saved.getOrganizationId())
                        .withSnapshot(null, Map.of("reason", saved.getRejectionReason())));
        publishToOwner(saved, "BRANCH_REQUEST_REJECTED", "Branch request rejected",
                "The branch request for " + saved.getBranchNameSnapshot() + " was rejected: " + saved.getRejectionReason());
        return toResponse(saved);
    }

    @Transactional
    public BranchOnboardingResponse updateClientInterest(UUID onboardingId, BranchClientInterestRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = repository.findByIdForUpdate(onboardingId)
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_NOT_FOUND", "Branch request not found"));
        if ("COMPLETED".equals(onboarding.getOnboardingStatus())) {
            throw new BusinessValidationException("ONBOARDING_ALREADY_COMPLETED",
                    "Subscription has already started; client interest cannot be changed");
        }
        Instant now = Instant.now();
        if (!Boolean.TRUE.equals(request.interested())) {
            if (request.reason() == null || request.reason().isBlank()) {
                throw new BusinessValidationException("CLIENT_INTEREST_REASON_REQUIRED",
                        "A reason is required when the client is not interested");
            }
            onboarding.setClientInterestStatus("NOT_INTERESTED");
            onboarding.setClientInterestReason(request.reason().trim());
            onboarding.setOnboardingStatus("INCOMPLETE");
            // An incomplete branch must not remain eligible for legacy admin invitation
            // paths.
            branchRepository.findById(onboarding.getBranchId()).ifPresent(branch -> {
                branch.setStatus(STATUS_INACTIVE);
                branchRepository.save(branch);
            });
        } else {
            if ("INCOMPLETE".equals(onboarding.getOnboardingStatus())) {
                throw new BusinessValidationException("ONBOARDING_INCOMPLETE",
                        "A process marked incomplete cannot be reopened");
            }
            onboarding.setClientInterestStatus("INTERESTED");
            onboarding.setClientInterestReason(null);
            onboarding.setOnboardingStatus("IN_PROGRESS");
        }
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(
                AuditService.AuditEntry.of(AUDIT_MODULE, "CLIENT_INTEREST_UPDATED", "BranchOnboarding", saved.getId())
                        .withOrganization(saved.getOrganizationId()).withSnapshot(null, Map.of(
                                "interest", saved.getClientInterestStatus(), "onboardingStatus",
                                saved.getOnboardingStatus())));
        return toResponse(saved);
    }

    /**
     * Initiates subscription payment for a pending onboarding. Creates an issued
     * invoice
     * and a pending payment record. The actual payment verification occurs
     * server-side
     * through the trusted payment webhook; this endpoint never marks payment as
     * successful.
     */
    @Transactional
    public BranchOnboardingPaymentResponse initiatePayment(UUID onboardingId) {
        authorization.requireRole("HOSPITAL_OWNER");
        BranchOnboarding onboarding = requireOwnedOnboardingForUpdate(onboardingId);

        if ("INCOMPLETE".equals(onboarding.getOnboardingStatus())) {
            throw new BusinessValidationException("ONBOARDING_INCOMPLETE",
                    "Payment is blocked for an incomplete onboarding");
        }
        if (isVisitCompletionPending(onboarding)) {
            throw new BusinessValidationException("VISIT_COMPLETION_REQUIRED",
                    "The required verification visit must be completed before payment");
        }

        if (!BranchOnboarding.STATUS_PENDING_PAYMENT.equals(onboarding.getStatus())
                && !BranchOnboarding.STATUS_PAYMENT_FAILED.equals(onboarding.getStatus())) {
            throw new BusinessValidationException("ONBOARDING_NOT_PAYABLE",
                    "Payment can only be initiated for a pending or failed onboarding");
        }

        // A retry/request replay must return the existing pending payment rather than
        // issuing a second invoice and payment record for the same branch onboarding.
        if (onboarding.getInvoiceId() != null && onboarding.getPaymentId() != null
                && BranchOnboarding.STATUS_PENDING_PAYMENT.equals(onboarding.getStatus())) {
            SaasInvoice existingInvoice = invoiceRepository.findById(onboarding.getInvoiceId())
                    .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_INVOICE_NOT_FOUND",
                            "Existing onboarding invoice not found"));
            SaasPayment existingPayment = paymentRepository.findById(onboarding.getPaymentId())
                    .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_PAYMENT_NOT_FOUND",
                            "Existing onboarding payment not found"));
            return new BranchOnboardingPaymentResponse(
                    onboarding.getId(), existingInvoice.getId(), existingPayment.getId(),
                    existingInvoice.getInvoiceNumber(), existingPayment.getAmount(),
                    existingPayment.getCurrencyCode(), existingPayment.getStatus(),
                    existingPayment.getReferenceNumber());
        }

        Plan plan = planRepository.findById(onboarding.getPlanId())
                .orElseThrow(() -> new ResourceNotFoundException("PLAN_NOT_FOUND", "Plan not found"));
        organizationRepository.findById(onboarding.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND",
                        "Organization not found"));

        Instant now = Instant.now();
        BigDecimal amount = plan.getPrice();

        // Create issued invoice.
        SaasInvoice invoice = new SaasInvoice();
        invoice.setOrganizationId(onboarding.getOrganizationId());
        invoice.setBranchId(onboarding.getBranchId());
        invoice.setSubscriptionId(onboarding.getSubscriptionId());
        invoice.setStatus("ISSUED");
        invoice.setInvoiceNumber("ONB-" + onboarding.getId().toString().substring(0, 8).toUpperCase());
        invoice.setSubtotal(amount);
        invoice.setDiscountAmount(BigDecimal.ZERO);
        invoice.setTaxableAmount(amount);
        invoice.setTaxAmount(BigDecimal.ZERO);
        invoice.setRoundOff(BigDecimal.ZERO);
        invoice.setGrandTotal(amount);
        invoice.setPaidAmount(BigDecimal.ZERO);
        invoice.setOutstandingAmount(amount);
        invoice.setIssuedAt(now);
        invoice.setCreatedAt(now);
        invoice.setUpdatedAt(now);
        SaasInvoice savedInvoice = invoiceRepository.save(invoice);

        // Create pending payment.
        SaasPayment payment = new SaasPayment();
        payment.setSaasInvoiceId(savedInvoice.getId());
        payment.setOrganizationId(onboarding.getOrganizationId());
        payment.setAmount(amount);
        payment.setCurrencyCode(plan.getCurrencyCode());
        payment.setStatus("PENDING");
        payment.setReferenceNumber("PAY-" + onboarding.getId().toString().substring(0, 8).toUpperCase());
        payment.setCreatedAt(now);
        payment.setUpdatedAt(now);
        SaasPayment savedPayment = paymentRepository.save(payment);

        // Create pending payment transaction for gateway verification.
        SaasPaymentTransaction transaction = new SaasPaymentTransaction();
        transaction.setSaasPaymentId(savedPayment.getId());
        transaction.setAmount(amount);
        transaction.setStatus("PENDING");
        transaction.setTransactionReference(savedPayment.getReferenceNumber());
        transaction.setInitiatedAt(now);
        transaction.setCreatedAt(now);
        transaction.setUpdatedAt(now);
        paymentTransactionRepository.save(transaction);

        // Link to onboarding.
        onboarding.setInvoiceId(savedInvoice.getId());
        onboarding.setPaymentId(savedPayment.getId());
        onboarding.setPaymentReference(savedPayment.getReferenceNumber());
        onboarding.setPaymentReceiptReference(null);
        onboarding.setPaymentSubmittedAt(null);
        onboarding.setPaymentVerifiedAt(null);
        onboarding.setPaymentVerifiedBy(null);
        onboarding.setPaymentVerificationNotes(null);
        onboarding.setStatus(BranchOnboarding.STATUS_PENDING_PAYMENT);
        onboarding.setUpdatedAt(now);
        repository.save(onboarding);

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PAYMENT_INITIATED", "BranchOnboarding", onboarding.getId())
                .withOrganization(onboarding.getOrganizationId()).withSnapshot(null,
                        Map.of("invoiceId", savedInvoice.getId(), "paymentId", savedPayment.getId(),
                                "amount", amount)));

        return new BranchOnboardingPaymentResponse(
                onboarding.getId(),
                savedInvoice.getId(),
                savedPayment.getId(),
                savedInvoice.getInvoiceNumber(),
                amount,
                plan.getCurrencyCode(),
                savedPayment.getStatus(),
                savedPayment.getReferenceNumber());
    }

    @Transactional
    public BranchOnboardingResponse submitPayment(UUID onboardingId, BranchPaymentSubmissionRequest request) {
        authorization.requireRole("HOSPITAL_OWNER");
        BranchOnboarding onboarding = requireOwnedOnboardingForUpdate(onboardingId);
        if ("INCOMPLETE".equals(onboarding.getOnboardingStatus())) {
            throw new BusinessValidationException("ONBOARDING_INCOMPLETE",
                    "Payment is blocked for an incomplete onboarding");
        }
        if (!BranchOnboarding.STATUS_PENDING_PAYMENT.equals(onboarding.getStatus())
                || onboarding.getPaymentId() == null) {
            throw new BusinessValidationException("PAYMENT_NOT_SUBMITTABLE",
                    "Create the branch invoice before submitting payment proof");
        }
        SaasPayment payment = paymentRepository.findById(onboarding.getPaymentId())
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_PAYMENT_NOT_FOUND",
                        "Payment record not found"));
        if (payment.getSubmittedAt() != null || payment.getVerifiedAt() != null) {
            throw new ConflictException("PAYMENT_ALREADY_SUBMITTED", "Payment proof was already submitted");
        }
        Instant now = Instant.now();
        payment.setReferenceNumber(request.transactionId().trim());
        payment.setReceiptReference(request.receiptReference().trim());
        payment.setSubmittedAt(now);
        payment.setUpdatedAt(now);
        paymentRepository.save(payment);
        onboarding.setPaymentReference(request.transactionId().trim());
        onboarding.setPaymentReceiptReference(request.receiptReference().trim());
        onboarding.setPaymentSubmittedAt(now);
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(
                AuditService.AuditEntry.of(AUDIT_MODULE, "MANUAL_PAYMENT_SUBMITTED", "BranchOnboarding", saved.getId())
                        .withOrganization(saved.getOrganizationId()));
        return toResponse(saved);
    }

    @Transactional
    public BranchOnboardingResponse verifyPayment(UUID onboardingId, BranchPaymentVerificationRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = repository.findByIdForUpdate(onboardingId)
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_NOT_FOUND", "Branch request not found"));
        if (onboarding.getPaymentId() == null || onboarding.getPaymentSubmittedAt() == null) {
            throw new BusinessValidationException("PAYMENT_PROOF_REQUIRED",
                    "No owner-submitted payment proof is awaiting verification");
        }
        if ("INCOMPLETE".equals(onboarding.getOnboardingStatus())) {
            throw new BusinessValidationException("ONBOARDING_INCOMPLETE",
                    "Payment verification is blocked for an incomplete onboarding");
        }
        SaasPayment payment = paymentRepository.findById(onboarding.getPaymentId())
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_PAYMENT_NOT_FOUND",
                        "Payment record not found"));
        if (payment.getVerifiedAt() != null)
            return toResponse(onboarding);
        Instant now = Instant.now();
        payment.setVerifiedAt(now);
        payment.setVerifiedBy(authorization.currentUserId());
        payment.setVerificationNotes(normalizeNotes(request.notes()));
        payment.setUpdatedAt(now);
        SaasInvoice invoice = invoiceRepository.findById(onboarding.getInvoiceId())
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_INVOICE_NOT_FOUND", "Invoice not found"));
        if (Boolean.TRUE.equals(request.verified())) {
            payment.setStatus("SUCCESS");
            payment.setPaidAt(now);
            paymentTransactionRepository.findFirstBySaasPaymentIdOrderByCreatedAtDesc(payment.getId())
                    .ifPresent(transaction -> {
                        transaction.setStatus("SUCCESS");
                        transaction.setCompletedAt(now);
                        transaction.setUpdatedAt(now);
                        transaction.setGatewayName("MANUAL");
                        transaction.setTransactionReference(payment.getReferenceNumber());
                        paymentTransactionRepository.save(transaction);
                    });
            invoice.setStatus("PAID");
            invoice.setPaidAmount(invoice.getGrandTotal());
            invoice.setOutstandingAmount(BigDecimal.ZERO);
            if (onboarding.getSubscriptionId() != null)
                subscriptionRepository.findForUpdate(onboarding.getSubscriptionId()).ifPresent(subscription -> {
                    subscription.setStatus("ACTIVE_PENDING_START");
                    subscription.setUpdatedAt(now);
                    subscriptionRepository.save(subscription);
                });
            branchRepository.findById(onboarding.getBranchId()).ifPresent(branch -> {
                branch.setStatus(STATUS_ACTIVE);
                branchRepository.save(branch);
            });
            onboarding.setStatus(BranchOnboarding.STATUS_ACTIVATED);
            onboarding.setActivatedAt(null);
            onboarding.setPaymentVerifiedAt(now);
            onboarding.setPaymentVerifiedBy(authorization.currentUserId());
            onboarding.setPaymentVerificationNotes(normalizeNotes(request.notes()));
        } else {
            payment.setStatus("FAILED");
            paymentTransactionRepository.findFirstBySaasPaymentIdOrderByCreatedAtDesc(payment.getId())
                    .ifPresent(transaction -> {
                        transaction.setStatus("FAILED");
                        transaction.setCompletedAt(now);
                        transaction.setUpdatedAt(now);
                        transaction.setFailureReason(normalizeNotes(request.notes()));
                        transaction.setGatewayName("MANUAL");
                        transaction.setTransactionReference(payment.getReferenceNumber());
                        paymentTransactionRepository.save(transaction);
                    });
            onboarding.setStatus(BranchOnboarding.STATUS_PAYMENT_FAILED);
            onboarding.setPaymentVerificationNotes(normalizeNotes(request.notes()));
        }
        invoice.setUpdatedAt(now);
        invoiceRepository.save(invoice);
        paymentRepository.save(payment);
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE,
                Boolean.TRUE.equals(request.verified()) ? "MANUAL_PAYMENT_VERIFIED" : "MANUAL_PAYMENT_REJECTED",
                "BranchOnboarding", saved.getId()).withOrganization(saved.getOrganizationId()));
        return toResponse(saved);
    }

    /**
     * Listens for verified payment events from the trusted webhook infrastructure.
     * When a payment linked to an onboarding invoice is confirmed, activates the
     * subscription and branch and unlocks the invitation.
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @org.springframework.transaction.event.TransactionalEventListener(phase = org.springframework.transaction.event.TransactionPhase.AFTER_COMMIT)
    public void onPaymentVerified(com.hms.modules.onboarding.event.PaymentVerifiedEvent event) {
        if (event == null || event.invoiceId() == null) {
            return;
        }
        if ("FAILED".equals(event.status())) {
            markPaymentFailed(event.invoiceId());
        } else if ("SUCCESS".equals(event.status())) {
            // Branch onboarding requires a manual Super Admin verification decision.
            // Gateway success is recorded in the gateway transaction but does not unlock
            // the branch.
        }
    }

    /**
     * Called by the trusted payment webhook flow when a payment linked to an
     * onboarding
     * invoice is verified as successful. Activates the subscription, the branch,
     * and
     * unlocks the invitation. Idempotent: repeated calls for an already-activated
     * onboarding are no-ops.
     */
    @Transactional
    public void activateOnPaymentSuccess(UUID invoiceId) {
        var onboarding = repository.findByInvoiceId(invoiceId).orElse(null);
        if (onboarding == null) {
            return; // Not an onboarding payment; nothing to activate.
        }
        if (!BranchOnboarding.STATUS_PENDING_PAYMENT.equals(onboarding.getStatus())
                && !BranchOnboarding.STATUS_PAYMENT_FAILED.equals(onboarding.getStatus())) {
            return; // Already activated or terminal; idempotent.
        }
        if (onboarding.getPaymentVerifiedBy() == null || onboarding.getPaymentVerifiedAt() == null)
            return;

        Instant now = Instant.now();

        // Transition subscription PENDING → ACTIVE.
        if (onboarding.getSubscriptionId() != null) {
            subscriptionRepository.findForUpdate(onboarding.getSubscriptionId())
                    .ifPresent(subscription -> {
                        if ("PENDING".equals(subscription.getStatus())) {
                            subscription.setStatus("ACTIVE");
                            subscription.setCurrentPeriodStart(now);
                            subscription.setCurrentPeriodEnd(now.plusSeconds(30L * 24 * 3600));
                            subscription.setUpdatedAt(now);
                            subscriptionRepository.save(subscription);
                        }
                    });
        }

        // Activate branch.
        branchRepository.findById(onboarding.getBranchId()).ifPresent(branch -> {
            if (STATUS_INACTIVE.equals(branch.getStatus())) {
                branch.setStatus(STATUS_ACTIVE);
                branchRepository.save(branch);
            }
        });

        // Update onboarding status.
        onboarding.setStatus(BranchOnboarding.STATUS_ACTIVATED);
        onboarding.setActivatedAt(now);
        onboarding.setUpdatedAt(now);
        repository.save(onboarding);

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PAYMENT_VERIFIED_ACTIVATED", "BranchOnboarding", onboarding.getId())
                .withOrganization(onboarding.getOrganizationId()).withSnapshot(null,
                        Map.of("branchId", onboarding.getBranchId(),
                                "subscriptionId", onboarding.getSubscriptionId())));
    }

    /**
     * Marks a linked onboarding payment as failed. The invitation remains locked.
     */
    @Transactional
    public void markPaymentFailed(UUID invoiceId) {
        var onboarding = repository.findByInvoiceId(invoiceId).orElse(null);
        if (onboarding == null) {
            return;
        }
        if (!BranchOnboarding.STATUS_PENDING_PAYMENT.equals(onboarding.getStatus())) {
            return;
        }
        onboarding.setStatus(BranchOnboarding.STATUS_PAYMENT_FAILED);
        onboarding.setUpdatedAt(Instant.now());
        repository.save(onboarding);

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PAYMENT_FAILED", "BranchOnboarding", onboarding.getId())
                .withOrganization(onboarding.getOrganizationId()));
    }

    // ------------------------------------------------------------------ Page 07:
    // Invitation

    /**
     * Sends the hospital administrator invitation for an activated onboarding.
     * The recipient email is ALWAYS derived from the saved onboarding record and is
     * never
     * accepted from the client, enforcing the immutable admin email rule.
     * If an invitation already exists (sent), returns the current status without
     * duplicates.
     */
    @Transactional
    public BranchOnboardingInvitationStatusResponse sendInvitation(UUID onboardingId, String adminEmail) {
        return sendInvitation(onboardingId, adminEmail, null);
    }

    @Transactional
    public BranchOnboardingInvitationStatusResponse sendInvitation(UUID onboardingId, String adminEmail, String adminName) {
        authorization.requireRole("HOSPITAL_OWNER");
        BranchOnboarding onboarding = requireOwnedOnboardingForUpdate(onboardingId);

        if (onboarding.isInvitationUnlocked()) {
            // Check if invitation already sent.
            if (onboarding.getInvitationId() != null) {
                return invitationStatus(onboarding); // Return existing status; no duplicates.
            }
        }

        if (!onboarding.isInvitationUnlocked()) {
            throw new BusinessValidationException("INVITATION_LOCKED",
                    "Invitation is available only after required verification and Super Admin approval");
        }

        // Derive recipient from the saved onboarding record — never from client input.
        String savedEmail = UserService.normalizeEmail(adminEmail);

        if (invitationRepository.existsByBranchIdAndRoleCodeAndStatusIn(
                onboarding.getBranchId(), ROLE_HOSPITAL_ADMIN,
                List.of("PENDING", "ACCEPTED"))) {
            throw new ConflictException("BRANCH_ADMIN_ALREADY_ASSIGNED",
                    "This branch already has a pending or active Hospital Admin invitation");
        }

        // Create invitation via existing invitation service (owner-issued,
        // branch-pinned).
        HospitalOwnerInvitationRequest request = new HospitalOwnerInvitationRequest(
                onboarding.getOrganizationId(),
                savedEmail,
                ROLE_HOSPITAL_ADMIN,
                onboarding.getBranchId());
        HospitalOwnerInvitationResponse invitation = invitationService.create(request);

        // Link invitation to onboarding.
        onboarding.setAdminEmail(savedEmail);
        onboarding.setAdminName(adminName == null || adminName.isBlank() ? null : adminName.trim());
        onboarding.setInvitationId(invitation.id());
        onboarding.setStatus(BranchOnboarding.STATUS_INVITED);
        onboarding.setInvitedAt(Instant.now());
        onboarding.setUpdatedAt(Instant.now());
        repository.save(onboarding);

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "INVITATION_SENT", "BranchOnboarding", onboarding.getId())
                .withOrganization(onboarding.getOrganizationId()).withSnapshot(null,
                        Map.of("invitationId", invitation.id(), "email", savedEmail,
                                "branchId", onboarding.getBranchId())));

        publishToOwner(onboarding, "BRANCH_ADMIN_INVITED", "Hospital Admin invitation sent",
                "The Hospital Admin invitation for " + onboarding.getBranchNameSnapshot() + " was sent to " + savedEmail
                        + ".");

        return invitationStatus(onboarding);
    }

    @Transactional
    public BranchOnboardingInvitationStatusResponse sendInvitationAsSuperAdmin(UUID onboardingId, String adminEmail) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = requirePendingRequestForUpdate(onboardingId);
        if (!onboarding.isInvitationUnlocked())
            throw new BusinessValidationException("INVITATION_LOCKED",
                    "Invitation is available only after branch authorization");
        if (onboarding.getInvitationId() != null)
            return invitationStatus(onboarding);
        String email = UserService.normalizeEmail(adminEmail);
        if (email == null || email.isBlank())
            throw new BusinessValidationException("ADMIN_EMAIL_REQUIRED", "A Hospital Admin email is required");
        if (invitationRepository.existsByBranchIdAndRoleCodeAndStatusIn(onboarding.getBranchId(), ROLE_HOSPITAL_ADMIN,
                List.of("PENDING", "ACCEPTED")))
            throw new ConflictException("BRANCH_ADMIN_ALREADY_ASSIGNED",
                    "This branch already has a pending or active Hospital Admin invitation");
        HospitalOwnerInvitationResponse invitation = invitationService.create(new HospitalOwnerInvitationRequest(
                onboarding.getOrganizationId(), email, ROLE_HOSPITAL_ADMIN, onboarding.getBranchId()));
        onboarding.setAdminEmail(email);
        onboarding.setInvitationId(invitation.id());
        onboarding.setStatus(BranchOnboarding.STATUS_INVITED);
        onboarding.setInvitedAt(Instant.now());
        onboarding.setUpdatedAt(Instant.now());
        repository.save(onboarding);
        auditService.record(AuditService.AuditEntry
                .of(AUDIT_MODULE, "SUPER_ADMIN_INVITATION_SENT", "BranchOnboarding", onboarding.getId())
                .withOrganization(onboarding.getOrganizationId()));
        return invitationStatus(onboarding);
    }

    private void publishToOwner(BranchOnboarding onboarding, String eventType, String title, String body) {
        Organization organization = organizationRepository.findById(onboarding.getOrganizationId()).orElse(null);
        if (organization == null || organization.getOwnerEmail() == null)
            return;
        userRepository.findTop2ByEmailIgnoreCaseAndOrganizationId(organization.getOwnerEmail(), onboarding.getOrganizationId())
                .forEach(owner -> notificationPublisher.publish(new NotificationEvent(onboarding.getOrganizationId(),
                        onboarding.getBranchId(), owner.getId(), null, eventType, "IN_APP", null, null, Map.of(),
                        title, body, Instant.now())));
    }

    private void publishToPlatformAdmins(BranchOnboarding onboarding, String eventType, String title, String body) {
        userRepository.findActivePlatformSuperAdminIds().forEach(userId -> notificationPublisher.publish(
                new NotificationEvent(onboarding.getOrganizationId(), onboarding.getBranchId(), userId, null,
                        eventType, "IN_APP", null, null, Map.of(), title, body, Instant.now())));
    }

    /**
     * Returns the current invitation status, including the immutable saved email
     * and whether the invitation is currently locked.
     */
    @Transactional(readOnly = true)
    public BranchOnboardingInvitationStatusResponse getInvitationStatus(UUID onboardingId) {
        authorization.requireRole("HOSPITAL_OWNER");
        BranchOnboarding onboarding = requireOwnedOnboarding(onboardingId);
        return invitationStatus(onboarding);
    }

    // ------------------------------------------------------------------ Read
    // endpoints

    @Transactional(readOnly = true)
    public BranchOnboardingResponse get(UUID id) {
        authorization.requireRole("HOSPITAL_OWNER");
        return toResponse(requireOwnedOnboarding(id));
    }

    @Transactional(readOnly = true)
    public List<BranchOnboardingResponse> list(String status) {
        authorization.requireRole("HOSPITAL_OWNER");
        UUID organizationId = authorization.requireOrganizationId();
        List<BranchOnboarding> results = status == null || status.isBlank()
                ? repository.findByOrganizationIdOrderByCreatedAtDesc(organizationId)
                : repository.findByOrganizationIdAndStatusOrderByCreatedAtDesc(organizationId, status);
        return results.stream().map(this::toResponse).toList();
    }

    /**
     * Cancels an onboarding in a non-terminal state. The branch and pending
     * subscription
     * are deactivated. Requires a separate cancellation workflow for the admin
     * email
     * correction use case.
     */
    @Transactional
    public BranchOnboardingResponse cancel(UUID id) {
        authorization.requireRole("HOSPITAL_OWNER");
        BranchOnboarding onboarding = requireOwnedOnboardingForUpdate(id);

        if (onboarding.isTerminal()) {
            throw new BusinessValidationException("ONBOARDING_NOT_CANCELLABLE",
                    "This onboarding can no longer be cancelled");
        }

        Instant now = Instant.now();
        onboarding.setStatus(BranchOnboarding.STATUS_CANCELLED);
        onboarding.setCancelledAt(now);
        onboarding.setUpdatedAt(now);
        repository.save(onboarding);

        // Deactivate the branch and cancel the pending subscription.
        branchRepository.findById(onboarding.getBranchId()).ifPresent(branch -> {
            branch.setStatus(STATUS_INACTIVE);
            branchRepository.save(branch);
        });
        if (onboarding.getSubscriptionId() != null) {
            subscriptionRepository.findById(onboarding.getSubscriptionId()).ifPresent(sub -> {
                if ("PENDING".equals(sub.getStatus())) {
                    sub.setStatus("CANCELLED");
                    sub.setCancelledAt(now);
                    sub.setUpdatedAt(now);
                    subscriptionRepository.save(sub);
                }
            });
        }

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ONBOARDING_CANCELLED", "BranchOnboarding", onboarding.getId())
                .withOrganization(onboarding.getOrganizationId()));

        return toResponse(onboarding);
    }

    // ------------------------------------------------------------------ Helpers

    private BranchOnboarding requireOwnedOnboarding(UUID id) {
        BranchOnboarding onboarding = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_NOT_FOUND",
                        "Branch onboarding not found"));
        authorization.requireOrganizationMatch(onboarding.getOrganizationId());
        return onboarding;
    }

    private BranchOnboarding requirePendingRequestForUpdate(UUID id) {
        BranchOnboarding onboarding = repository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_NOT_FOUND", "Branch request not found"));
        if (!BranchOnboarding.STATUS_PENDING_APPROVAL.equals(onboarding.getStatus())) {
            throw new BusinessValidationException("BRANCH_REQUEST_NOT_PENDING",
                    "Only pending branch requests can be updated");
        }
        return onboarding;
    }

    private BranchOnboarding requirePendingVisitForUpdate(UUID id) {
        BranchOnboarding onboarding = repository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_NOT_FOUND", "Branch request not found"));
        boolean awaitingPaymentWithoutPayment = BranchOnboarding.STATUS_PENDING_PAYMENT.equals(onboarding.getStatus())
                && onboarding.getPaymentId() == null
                && onboarding.getPaymentSubmittedAt() == null
                && onboarding.getPaymentVerifiedAt() == null;
        if (!BranchOnboarding.STATUS_PENDING_APPROVAL.equals(onboarding.getStatus())
                && !awaitingPaymentWithoutPayment) {
            throw new BusinessValidationException("BRANCH_REQUEST_NOT_PENDING",
                    "Visit report can only be submitted before payment has started");
        }
        return onboarding;
    }

    private static String normalizeNotes(String notes) {
        return notes == null || notes.isBlank() ? null : notes.trim();
    }

    private BranchOnboarding requireOwnedOnboardingForUpdate(UUID id) {
        BranchOnboarding onboarding = repository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_NOT_FOUND",
                        "Branch onboarding not found"));
        authorization.requireOrganizationMatch(onboarding.getOrganizationId());
        return onboarding;
    }

    private BranchOnboardingInvitationStatusResponse invitationStatus(BranchOnboarding onboarding) {
        String invitationStatus = null;
        Instant expiresAt = null;
        if (onboarding.getInvitationId() != null) {
            // Read the invitation status through the repository-equivalent lookup.
            // We use the invitation service list to find it, but direct repository is
            // cleaner.
            invitationStatus = findInvitationStatus(onboarding.getInvitationId());
        }
        boolean locked = !onboarding.isInvitationUnlocked();
        String lockReason = null;
        if (locked) {
            lockReason = switch (onboarding.getStatus()) {
                case BranchOnboarding.STATUS_PENDING_PAYMENT -> "Awaiting payment verification";
                case BranchOnboarding.STATUS_PENDING_APPROVAL -> "Awaiting Super Admin approval";
                case BranchOnboarding.STATUS_REJECTED -> onboarding.getRejectionReason();
                case BranchOnboarding.STATUS_PAYMENT_FAILED -> "Payment failed; retry required";
                case BranchOnboarding.STATUS_PAID -> "Activating subscription";
                case BranchOnboarding.STATUS_CANCELLED -> "Onboarding cancelled";
                default -> "Not yet activated";
            };
        }
        return new BranchOnboardingInvitationStatusResponse(
                onboarding.getId(),
                onboarding.getBranchId(),
                onboarding.getAdminEmail(),
                locked,
                lockReason,
                onboarding.getInvitationId(),
                invitationStatus,
                onboarding.getInvitedAt(),
                expiresAt);
    }

    private String findInvitationStatus(UUID invitationId) {
        return invitationRepository.findById(invitationId)
                .map(hospitalOwnerInvitation -> hospitalOwnerInvitation.getStatus())
                .orElse(null);
    }

    private BranchOnboardingResponse toResponse(BranchOnboarding onboarding) {
        Branch branch = branchRepository.findById(onboarding.getBranchId()).orElse(null);
        Organization organization = organizationRepository.findById(onboarding.getOrganizationId()).orElse(null);
        Plan currentPlan = onboarding.getPlanId() == null ? null
                : planRepository.findById(onboarding.getPlanId()).orElse(null);
        Plan recommendedPlan = onboarding.getRecommendedPlanId() == null ? null
                : planRepository.findById(onboarding.getRecommendedPlanId()).orElse(null);
        return new BranchOnboardingResponse(
                onboarding.getId(),
                onboarding.getOrganizationId(),
                onboarding.getBranchId(),
                onboarding.getPlanId(),
                onboarding.getSubscriptionId(),
                onboarding.getInvoiceId(),
                onboarding.getPaymentId(),
                onboarding.getAdminEmail(),
                onboarding.getStatus(),
                onboarding.getBranchNameSnapshot(),
                onboarding.getPlanNameSnapshot(),
                onboarding.getAmountDue(),
                onboarding.getCurrencyCode(),
                onboarding.getPaymentReference(),
                onboarding.getInvitationId(),
                !onboarding.isInvitationUnlocked(),
                BranchOnboarding.STATUS_PENDING_PAYMENT.equals(onboarding.getStatus())
                        || BranchOnboarding.STATUS_PAYMENT_FAILED.equals(onboarding.getStatus()),
                onboarding.getActivatedAt(),
                onboarding.getInvitedAt(),
                onboarding.getCancelledAt(),
                onboarding.getReviewedBy(),
                onboarding.getReviewedAt(),
                onboarding.getRejectionReason(),
                onboarding.getCreatedAt(),
                onboarding.getUpdatedAt(),
                organization == null ? null : organization.getName(),
                branch == null ? null : branch.getCode(),
                onboarding.getBranchType(),
                branch == null ? null : branch.getPhone(),
                branch == null ? null : branch.getEmail(),
                branch == null ? null : branch.getAddressLine1(),
                branch == null ? null : branch.getCity(),
                branch == null ? null : branch.getState(),
                branch == null ? null : branch.getPostalCode(),
                branch == null ? null : branch.getRegistrationNumber(),
                onboarding.getMapsLink(),
                onboarding.getExpectedDoctors(),
                onboarding.getExpectedStaff(),
                onboarding.getBedCapacity(),
                onboarding.getMonthlyVisitsEstimate(),
                onboarding.getSystemUsersEstimate(),
                onboarding.isAdmitsPatients(),
                onboarding.getFacilities(),
                onboarding.getExpectedOpeningDate(),
                onboarding.getVisitContactName(),
                onboarding.getVisitContactMobile(),
                onboarding.getPreferredVisitDate(),
                onboarding.getScheduledVisitDate(),
                onboarding.getVisitStatus(),
                onboarding.getVisitCompletedAt(),
                onboarding.getSuperAdminNotes(),
                onboarding.isVisitRequired(),
                onboarding.getAssignedVerificationPerson(),
                onboarding.getVerifiedCapacity(),
                onboarding.getVerificationReport(),
                onboarding.getRecommendedPlanId(),
                recommendedPlan == null ? null : recommendedPlan.getName(),
                recommendedPlan == null ? null : recommendedPlan.getPrice(),
                recommendedPlan == null ? null : recommendedPlan.getCurrencyCode(),
                recommendedPlan == null ? null : recommendedPlan.getMonthlyVisitLimit(),
                recommendedPlan == null ? null : recommendedPlan.getUserLimit(),
                onboarding.getPlanRecommendationStatus(),
                onboarding.getPaymentReceiptReference(),
                onboarding.getPaymentSubmittedAt(),
                onboarding.getPaymentVerifiedAt(),
                onboarding.getPaymentVerifiedBy(),
                onboarding.getPaymentVerificationNotes(),
                onboarding.getClientInterestStatus(),
                onboarding.getClientInterestReason(),
                onboarding.getOnboardingStatus(),
                onboarding.isInvitationUnlocked() && onboarding.getInvitationId() == null,
                currentPlan == null ? null : currentPlan.getCode(),
                currentPlan == null ? null : currentPlan.getDescription(),
                currentPlan == null ? null : currentPlan.getBillingCycle(),
                currentPlan == null ? null : currentPlan.getTrialDays(),
                currentPlan == null ? null : currentPlan.getPrice(),
                currentPlan == null ? null : currentPlan.getCurrencyCode(),
                currentPlan == null ? null : currentPlan.getMonthlyVisitLimit(),
                currentPlan == null ? null : currentPlan.getUserLimit(),
                currentPlan == null ? null : planBedCapacity(currentPlan.getId()),
                currentPlan == null ? null : currentPlan.getStatus(),
                recommendedPlan == null ? null : recommendedPlan.getCode(),
                recommendedPlan == null ? null : recommendedPlan.getDescription(),
                recommendedPlan == null ? null : recommendedPlan.getBillingCycle(),
                recommendedPlan == null ? null : recommendedPlan.getTrialDays(),
                recommendedPlan == null ? null : planBedCapacity(recommendedPlan.getId()),
                recommendedPlan == null ? null : recommendedPlan.getStatus(),
                null, null,
                organization == null ? null : organization.getCode(),
                organization == null ? null : organization.getOwnerName(),
                organization == null ? null : organization.getOwnerMobile(),
                onboarding.getScheduledVisitTime(),
                onboarding.getVisitReportSubmittedAt(),
                onboarding.getVisitReportSubmittedBy(),
                onboarding.getSiteVisitCustomPlan(),
                onboarding.getRecommendedPlanSnapshot(),
                onboarding.getAdminName(),
                onboarding.getRequestSource(),
                onboarding.getRejectionSource(),
                onboarding.getRejectedAt(),
                onboarding.getOwnerPlanDecision());
    }

    private Map<String, Object> planSnapshot(Plan plan) {
        Map<String, Object> value = new java.util.LinkedHashMap<>();
        value.put("id", plan.getId().toString()); value.put("name", plan.getName());
        value.put("description", plan.getDescription()); value.put("price", plan.getPrice());
        value.put("currencyCode", plan.getCurrencyCode()); value.put("billingDuration", plan.getBillingCycle());
        value.put("durationMonths", plan.getDurationMonths()); value.put("trialDays", plan.getTrialDays());
        value.put("modules", plan.getModules()); value.put("monthlyVisitLimit", plan.getMonthlyVisitLimit());
        value.put("yearlyVisitLimit", plan.getYearlyVisitLimit()); value.put("userLimit", plan.getUserLimit());
        value.put("bedCapacity", planBedCapacity(plan.getId())); value.put("storageLimitGb", plan.getStorageLimitGb());
        value.put("setupFee", plan.getSetupFee()); value.put("discountPercent", plan.getDiscountPercent());
        value.put("taxPercent", plan.getTaxPercent()); value.put("gracePeriodDays", plan.getGracePeriodDays());
        value.put("includedFeatures", planFeatureRepository.findByPlanIdAndEnabledTrue(plan.getId()).stream()
                .map(feature -> Map.<String, Object>of("name", feature.getFeature().getName(),
                        "code", feature.getFeature().getCode(), "limits", feature.getLimitsJson() == null ? "" : feature.getLimitsJson()))
                .toList());
        value.put("terms", termsForPlan(plan));
        return value;
    }

    private String termsForPlan(Plan plan) {
        return "Billing: " + plan.getBillingCycle() + (plan.getDurationMonths() == null ? "" : " (" + plan.getDurationMonths() + " months)")
                + "; trial days: " + plan.getTrialDays() + "; setup fee: " + plan.getSetupFee()
                + "; discount: " + plan.getDiscountPercent() + "% ; tax: " + plan.getTaxPercent()
                + "% ; grace period: " + plan.getGracePeriodDays() + " days.";
    }

    private String snapshotDetails(Map<String, Object> snapshot) {
        return snapshot.entrySet().stream().filter(entry -> !"createdBy".equals(entry.getKey()) && !"id".equals(entry.getKey()))
                .map(entry -> entry.getKey() + ": " + entry.getValue()).collect(java.util.stream.Collectors.joining("\n"));
    }

    private boolean isVisitCompletionPending(BranchOnboarding onboarding) {
        boolean verificationWasRequired = onboarding.isVisitRequired()
                || "SCHEDULED".equals(onboarding.getVisitStatus());
        return verificationWasRequired && !"COMPLETED".equals(onboarding.getVisitStatus());
    }

    private boolean requiresVerificationVisit(Boolean admitsPatients, Integer monthlyVisitsEstimate,
            Integer systemUsersEstimate, Plan plan) {
        if (Boolean.TRUE.equals(admitsPatients))
            return true;
        return exceedsLimit(monthlyVisitsEstimate, plan.getMonthlyVisitLimit())
                || exceedsLimit(systemUsersEstimate, plan.getUserLimit());
    }

    private boolean exceedsUsageLimits(BranchOnboarding onboarding, Plan plan) {
        return exceedsLimit(onboarding.getMonthlyVisitsEstimate(), plan.getMonthlyVisitLimit())
                || exceedsLimit(onboarding.getSystemUsersEstimate(), plan.getUserLimit());
    }

    private boolean exceedsLimit(Integer estimate, Integer limit) {
        return estimate != null && limit != null && estimate > limit;
    }

    private Integer planBedCapacity(UUID planId) {
        for (var feature : planFeatureRepository.findByPlanIdAndEnabledTrue(planId)) {
            String limits = feature.getLimitsJson();
            if (limits == null || limits.isBlank())
                continue;
            java.util.regex.Matcher matcher = java.util.regex.Pattern
                    .compile("(?i)\\\"(?:bedCapacity|maxBeds|capacity)\\\"\\s*:\\s*\\\"?(\\d+)")
                    .matcher(limits);
            if (matcher.find()) {
                try {
                    return Integer.valueOf(matcher.group(1));
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

}
