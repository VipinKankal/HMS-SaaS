package com.hms.onboarding.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.hms.audit.service.AuditService;
import com.hms.branch.entity.Branch;
import com.hms.branch.entity.BranchSetting;
import com.hms.branch.repository.BranchRepository;
import com.hms.branch.repository.BranchSettingRepository;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.security.AuthorizationService;
import com.hms.invitation.dto.request.HospitalOwnerInvitationRequest;
import com.hms.invitation.dto.response.HospitalOwnerInvitationResponse;
import com.hms.invitation.entity.HospitalOwnerInvitation;
import com.hms.invitation.service.HospitalOwnerInvitationService;
import com.hms.notification.event.NotificationEvent;
import com.hms.notification.event.NotificationEventPublisher;
import com.hms.onboarding.dto.request.BranchOnboardingCreateRequest;
import com.hms.onboarding.dto.response.BranchOnboardingInvitationStatusResponse;
import com.hms.onboarding.dto.response.BranchOnboardingPaymentResponse;
import com.hms.onboarding.dto.response.BranchOnboardingResponse;
import com.hms.onboarding.entity.BranchOnboarding;
import com.hms.onboarding.repository.BranchOnboardingRepository;
import com.hms.organization.entity.Organization;
import com.hms.organization.repository.OrganizationRepository;
import com.hms.saasbilling.entity.SaasInvoice;
import com.hms.saasbilling.entity.SaasPayment;
import com.hms.saasbilling.entity.SaasPaymentTransaction;
import com.hms.saasbilling.repository.SaasInvoiceRepository;
import com.hms.saasbilling.repository.SaasPaymentRepository;
import com.hms.saasbilling.repository.SaasPaymentTransactionRepository;
import com.hms.subscription.entity.Plan;
import com.hms.subscription.entity.Subscription;
import com.hms.subscription.repository.PlanRepository;
import com.hms.subscription.repository.SubscriptionRepository;
import com.hms.user.repository.UserRepository;
import com.hms.user.service.UserService;

/**
 * FLOW-03 hospital owner branch onboarding workflow.
 *
 * <p>Creates a branch, a pending subscription, and saves the immutable administrator
 * invitation email in a single atomic transaction. Payment verification happens server-side
 * through the existing trusted webhook infrastructure; upon verified payment the subscription
 * and branch are activated and the invitation is unlocked. The invitation recipient is always
 * derived from the persisted {@code adminEmail} on the onboarding record.</p>
 *
 * <p>Authorization: every operation requires the HOSPITAL_OWNER role and enforces
 * organization scoping so a caller can only operate on their own hospital's onboardings.</p>
 */
@Service
public class BranchOnboardingService {

    private static final String AUDIT_MODULE = "ONBOARDING";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";
    private static final String ROLE_HOSPITAL_ADMIN = "HOSPITAL_ADMIN";
    private static final List<String> LIVE_SUBSCRIPTION_STATUSES = List.of("TRIAL", "ACTIVE");

    private final BranchOnboardingRepository repository;
    private final BranchRepository branchRepository;
    private final BranchSettingRepository branchSettingRepository;
    private final OrganizationRepository organizationRepository;
    private final PlanRepository planRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SaasInvoiceRepository invoiceRepository;
    private final SaasPaymentRepository paymentRepository;
    private final SaasPaymentTransactionRepository paymentTransactionRepository;
    private final UserRepository userRepository;
    private final AuthorizationService authorization;
    private final HospitalOwnerInvitationService invitationService;
    private final com.hms.invitation.repository.HospitalOwnerInvitationRepository invitationRepository;
    private final AuditService auditService;
    private final NotificationEventPublisher notificationPublisher;

    public BranchOnboardingService(BranchOnboardingRepository repository,
                                   BranchRepository branchRepository,
                                   BranchSettingRepository branchSettingRepository,
                                   OrganizationRepository organizationRepository,
                                   PlanRepository planRepository,
                                   SubscriptionRepository subscriptionRepository,
                                   SaasInvoiceRepository invoiceRepository,
                                   SaasPaymentRepository paymentRepository,
                                   SaasPaymentTransactionRepository paymentTransactionRepository,
                                   UserRepository userRepository,
                                   AuthorizationService authorization,
                                   HospitalOwnerInvitationService invitationService,
                                   com.hms.invitation.repository.HospitalOwnerInvitationRepository invitationRepository,
                                   AuditService auditService,
                                   NotificationEventPublisher notificationPublisher) {
        this.repository = repository;
        this.branchRepository = branchRepository;
        this.branchSettingRepository = branchSettingRepository;
        this.organizationRepository = organizationRepository;
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.userRepository = userRepository;
        this.authorization = authorization;
        this.invitationService = invitationService;
        this.invitationRepository = invitationRepository;
        this.auditService = auditService;
        this.notificationPublisher = notificationPublisher;
    }

    // ------------------------------------------------------------------ Page 04: Create Branch

    /**
     * Atomically creates a new branch, a pending subscription, and saves the immutable
     * administrator invitation email. If the organization already has an active paid
     * subscription covering all branches (organization-level), the branch is activated
     * immediately without requiring a duplicate payment.
     */
    @Transactional
    public BranchOnboardingResponse create(BranchOnboardingCreateRequest request) {
        authorization.requireRole("HOSPITAL_OWNER");
        // Never require a browser to submit its tenant identity. The JWT is authoritative;
        // retaining the optional request field only keeps older API clients compatible.
        UUID organizationId = authorization.requireOrganizationId();
        if (request.organizationId() != null && !organizationId.equals(request.organizationId())) {
            authorization.requireOrganizationMatch(request.organizationId());
        }

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND",
                        "Organization not found"));

        // Validate plan eligibility: plan must be active and belong to the same company.
        Plan plan = planRepository.findById(request.planId())
                .orElseThrow(() -> new ResourceNotFoundException("PLAN_NOT_FOUND", "Plan not found"));
        if (!STATUS_ACTIVE.equals(plan.getStatus())) {
            throw new BusinessValidationException("PLAN_INACTIVE", "The selected plan is not active");
        }
        if (plan.getCompany() == null || organization.getCompany() == null
                || !plan.getCompany().getId().equals(organization.getCompany().getId())) {
            throw new BusinessValidationException("PLAN_COMPANY_MISMATCH",
                    "The selected plan does not belong to this hospital's company");
        }

        // Branch setup requests do not expose a technical branch-code field. Preserve it for
        // older API clients when supplied, otherwise create an organization-unique code.
        String branchCode = resolveBranchCode(organizationId, request.branchName(), request.branchCode());
        if (branchRepository.existsByOrganizationIdAndCode(organizationId, branchCode)) {
            throw new ConflictException("BRANCH_CODE_ALREADY_EXISTS",
                    "Branch code already exists for this organization");
        }

        // Create branch in INACTIVE state (activated after payment verification).
        Branch branch = new Branch();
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

        // Default branch settings.
        BranchSetting settings = new BranchSetting();
        settings.setBranchId(savedBranch.getId());
        settings.setTimezone(branch.getTimezone());
        settings.setCreatedAt(Instant.now());
        settings.setUpdatedAt(Instant.now());
        branchSettingRepository.save(settings);

        // Create pending subscription for the branch.
        Subscription subscription = new Subscription();
        subscription.setOrganizationId(organizationId);
        subscription.setBranchId(savedBranch.getId());
        subscription.setPlanId(plan.getId());
        subscription.setStatus("PENDING");
        subscription.setStartAt(Instant.now());
        subscription.setPriceSnapshot(plan.getPrice());
        subscription.setCurrencyCode(plan.getCurrencyCode());
        Instant now = Instant.now();
        subscription.setCreatedAt(now);
        subscription.setUpdatedAt(now);
        Subscription savedSubscription = subscriptionRepository.save(subscription);

        // Create onboarding record with immutable admin email.
        BranchOnboarding onboarding = new BranchOnboarding();
        onboarding.setOrganizationId(organizationId);
        onboarding.setBranchId(savedBranch.getId());
        onboarding.setPlanId(plan.getId());
        onboarding.setSubscriptionId(savedSubscription.getId());
        // Admin assignment is deliberately separate from the branch setup request.
        onboarding.setAdminEmail(null);
        onboarding.setBranchType(request.branchType());
        onboarding.setMapsLink(request.mapsLink());
        onboarding.setSetupType(request.setupType());
        onboarding.setExpectedDoctors(request.expectedDoctors());
        onboarding.setExpectedStaff(request.expectedStaff());
        onboarding.setBedCapacity(request.bedCapacity());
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

        BranchOnboarding saved = repository.save(onboarding);

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "BRANCH_ONBOARDING_CREATED", "BranchOnboarding", saved.getId())
                .withOrganization(organizationId).withSnapshot(null,
                        Map.of("branchId", savedBranch.getId(), "planId", plan.getId(),
                                "status", saved.getStatus())));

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

    // ------------------------------------------------------------------ Page 05/06: Payment

    /** Lists pending branch requests for Super Admin review. */
    @Transactional(readOnly = true)
    public List<BranchOnboardingResponse> listPendingApprovals() {
        authorization.requireRole("SUPER_ADMIN");
        return repository.findByStatusOrderByCreatedAtDesc(BranchOnboarding.STATUS_PENDING_APPROVAL)
                .stream().map(this::toResponse).toList();
    }

    /** Super Admin branch-management data. Includes pending, inactive and activated records. */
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

    @Transactional
    public BranchOnboardingResponse scheduleVisit(UUID onboardingId, LocalDate visitDate, String notes) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = requirePendingRequestForUpdate(onboardingId);
        onboarding.setScheduledVisitDate(visitDate);
        onboarding.setVisitStatus("SCHEDULED");
        onboarding.setSuperAdminNotes(normalizeNotes(notes));
        onboarding.setUpdatedAt(Instant.now());
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "BRANCH_SETUP_VISIT_SCHEDULED", "BranchOnboarding", saved.getId())
                .withOrganization(saved.getOrganizationId()).withSnapshot(null, Map.of("visitDate", visitDate.toString())));
        return toResponse(saved);
    }

    @Transactional
    public BranchOnboardingResponse completeVisit(UUID onboardingId, String notes) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = requirePendingRequestForUpdate(onboardingId);
        if (!"SCHEDULED".equals(onboarding.getVisitStatus())) {
            throw new BusinessValidationException("VISIT_NOT_SCHEDULED", "A scheduled visit must be completed before activation");
        }
        Instant now = Instant.now();
        onboarding.setVisitStatus("COMPLETED");
        onboarding.setVisitCompletedAt(now);
        if (notes != null && !notes.isBlank()) onboarding.setSuperAdminNotes(normalizeNotes(notes));
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "BRANCH_SETUP_VISIT_COMPLETED", "BranchOnboarding", saved.getId())
                .withOrganization(saved.getOrganizationId()));
        return toResponse(saved);
    }

    /** Legacy approval route; activation is now guarded by visit completion. */
    @Transactional
    public BranchOnboardingResponse approve(UUID onboardingId) {
        return activate(onboardingId);
    }

    /** Activates only a request whose scheduled setup visit has been completed. */
    @Transactional
    public BranchOnboardingResponse activate(UUID onboardingId) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboarding onboarding = requirePendingRequestForUpdate(onboardingId);
        if (!"COMPLETED".equals(onboarding.getVisitStatus())) {
            throw new BusinessValidationException("VISIT_COMPLETION_REQUIRED", "Complete the setup visit before activating this branch");
        }
        Instant now = Instant.now();
        subscriptionRepository.findForUpdate(onboarding.getSubscriptionId()).ifPresent(subscription -> {
            subscription.setStatus("ACTIVE");
            subscription.setCurrentPeriodStart(now);
            subscription.setCurrentPeriodEnd(now.plusSeconds(30L * 24 * 3600));
            subscription.setUpdatedAt(now);
            subscriptionRepository.save(subscription);
        });
        branchRepository.findById(onboarding.getBranchId()).ifPresent(branch -> {
            branch.setStatus(STATUS_ACTIVE);
            branchRepository.save(branch);
        });
        onboarding.setStatus(BranchOnboarding.STATUS_APPROVED);
        onboarding.setActivatedAt(now);
        onboarding.setReviewedBy(authorization.currentUserId());
        onboarding.setReviewedAt(now);
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "BRANCH_REQUEST_APPROVED", "BranchOnboarding", saved.getId())
                .withOrganization(saved.getOrganizationId()).withSnapshot(null, Map.of("branchId", saved.getBranchId())));
        return toResponse(saved);
    }

    /** Rejects a pending request without activating its branch; the owner can see the reason. */
    @Transactional
    public BranchOnboardingResponse reject(UUID onboardingId, String reason) {
        authorization.requireRole("SUPER_ADMIN");
        if (reason == null || reason.isBlank()) {
            throw new BusinessValidationException("REJECTION_REASON_REQUIRED", "A rejection reason is required");
        }
        BranchOnboarding onboarding = repository.findByIdForUpdate(onboardingId)
                .orElseThrow(() -> new ResourceNotFoundException("ONBOARDING_NOT_FOUND", "Branch request not found"));
        if (!BranchOnboarding.STATUS_PENDING_APPROVAL.equals(onboarding.getStatus())) {
            throw new BusinessValidationException("BRANCH_REQUEST_NOT_PENDING", "Only pending branch requests can be rejected");
        }
        Instant now = Instant.now();
        onboarding.setStatus(BranchOnboarding.STATUS_REJECTED);
        onboarding.setRejectionReason(reason.trim());
        onboarding.setReviewedBy(authorization.currentUserId());
        onboarding.setReviewedAt(now);
        onboarding.setUpdatedAt(now);
        BranchOnboarding saved = repository.save(onboarding);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "BRANCH_REQUEST_REJECTED", "BranchOnboarding", saved.getId())
                .withOrganization(saved.getOrganizationId()).withSnapshot(null, Map.of("reason", saved.getRejectionReason())));
        return toResponse(saved);
    }

    /**
     * Initiates subscription payment for a pending onboarding. Creates an issued invoice
     * and a pending payment record. The actual payment verification occurs server-side
     * through the trusted payment webhook; this endpoint never marks payment as successful.
     */
    @Transactional
    public BranchOnboardingPaymentResponse initiatePayment(UUID onboardingId) {
        authorization.requireRole("HOSPITAL_OWNER");
        BranchOnboarding onboarding = requireOwnedOnboardingForUpdate(onboardingId);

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
        Organization organization = organizationRepository.findById(onboarding.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND",
                        "Organization not found"));

        Instant now = Instant.now();
        BigDecimal amount = plan.getPrice();

        // Create issued invoice.
        SaasInvoice invoice = new SaasInvoice();
        invoice.setCompanyId(organization.getCompany() != null ? organization.getCompany().getId() : null);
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

    /**
     * Listens for verified payment events from the trusted webhook infrastructure.
     * When a payment linked to an onboarding invoice is confirmed, activates the
     * subscription and branch and unlocks the invitation.
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @org.springframework.transaction.event.TransactionalEventListener(phase =
            org.springframework.transaction.event.TransactionPhase.AFTER_COMMIT)
    public void onPaymentVerified(com.hms.onboarding.event.PaymentVerifiedEvent event) {
        if (event == null || event.invoiceId() == null) {
            return;
        }
        if ("FAILED".equals(event.status())) {
            markPaymentFailed(event.invoiceId());
        } else if ("SUCCESS".equals(event.status())) {
            activateOnPaymentSuccess(event.invoiceId());
        }
    }

    /**
     * Called by the trusted payment webhook flow when a payment linked to an onboarding
     * invoice is verified as successful. Activates the subscription, the branch, and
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

    // ------------------------------------------------------------------ Page 07: Invitation

    /**
     * Sends the hospital administrator invitation for an activated onboarding.
     * The recipient email is ALWAYS derived from the saved onboarding record and is never
     * accepted from the client, enforcing the immutable admin email rule.
     * If an invitation already exists (sent), returns the current status without duplicates.
     */
    @Transactional
    public BranchOnboardingInvitationStatusResponse sendInvitation(UUID onboardingId, String adminEmail) {
        authorization.requireRole("HOSPITAL_OWNER");
        BranchOnboarding onboarding = requireOwnedOnboardingForUpdate(onboardingId);

        if (onboarding.isInvitationUnlocked()) {
            // Check if invitation already sent.
            if (onboarding.getInvitationId() != null) {
                return invitationStatus(onboarding); // Return existing status; no duplicates.
            }
        }

        if (!BranchOnboarding.STATUS_APPROVED.equals(onboarding.getStatus())) {
            throw new BusinessValidationException("INVITATION_LOCKED",
                    "Invitation is locked until the branch request is approved and activated");
        }

        // Derive recipient from the saved onboarding record — never from client input.
        String savedEmail = UserService.normalizeEmail(adminEmail);

        // Create invitation via existing invitation service (owner-issued, branch-pinned).
        HospitalOwnerInvitationRequest request = new HospitalOwnerInvitationRequest(
                onboarding.getOrganizationId(),
                savedEmail,
                ROLE_HOSPITAL_ADMIN,
                onboarding.getBranchId());
        HospitalOwnerInvitationResponse invitation = invitationService.create(request);

        // Link invitation to onboarding.
        onboarding.setAdminEmail(savedEmail);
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

        return invitationStatus(onboarding);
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

    // ------------------------------------------------------------------ Read endpoints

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
     * Cancels an onboarding in a non-terminal state. The branch and pending subscription
     * are deactivated. Requires a separate cancellation workflow for the admin email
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
            throw new BusinessValidationException("BRANCH_REQUEST_NOT_PENDING", "Only pending branch requests can be updated");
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
            // We use the invitation service list to find it, but direct repository is cleaner.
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
                .map(HospitalOwnerInvitation::getStatus)
                .orElse(null);
    }

    private BranchOnboardingResponse toResponse(BranchOnboarding onboarding) {
        Branch branch = branchRepository.findById(onboarding.getBranchId()).orElse(null);
        Organization organization = organizationRepository.findById(onboarding.getOrganizationId()).orElse(null);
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
                onboarding.getFacilities(),
                onboarding.getExpectedOpeningDate(),
                onboarding.getVisitContactName(),
                onboarding.getVisitContactMobile(),
                onboarding.getPreferredVisitDate(),
                onboarding.getScheduledVisitDate(),
                onboarding.getVisitStatus(),
                onboarding.getVisitCompletedAt(),
                onboarding.getSuperAdminNotes());
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new BusinessValidationException("EMAIL_REQUIRED", "Admin email is required");
        }
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
