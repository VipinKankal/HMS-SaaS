package com.hms.onboarding.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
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
        UUID organizationId = request.organizationId();
        authorization.requireOrganizationMatch(organizationId);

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

        // Validate branch code uniqueness within the organization.
        if (branchRepository.existsByOrganizationIdAndCode(organizationId, request.branchCode())) {
            throw new ConflictException("BRANCH_CODE_ALREADY_EXISTS",
                    "Branch code already exists for this organization");
        }

        // Validate admin email uniqueness within the organization.
        String normalizedEmail = normalizeEmail(request.adminEmail());
        if (userRepository.existsByEmailIgnoreCaseAndOrganizationId(normalizedEmail, organizationId)) {
            throw new ConflictException("USER_EMAIL_EXISTS",
                    "A user with this email already exists in this hospital");
        }
        if (repository.findByOrganizationIdAndAdminEmailAndStatusNot(
                organizationId, normalizedEmail, BranchOnboarding.STATUS_CANCELLED).isPresent()) {
            throw new ConflictException("ONBOARDING_EMAIL_EXISTS",
                    "An onboarding with this admin email already exists for this hospital");
        }

        // Create branch in INACTIVE state (activated after payment verification).
        Branch branch = new Branch();
        branch.setOrganization(organization);
        branch.setName(request.branchName());
        branch.setCode(request.branchCode());
        branch.setAddressLine1(request.addressLine1());
        branch.setAddressLine2(request.addressLine2());
        branch.setCity(request.city());
        branch.setState(request.state());
        branch.setCountry(request.country());
        branch.setPostalCode(request.postalCode());
        branch.setPhone(request.phone());
        branch.setEmail(request.email());
        branch.setTimezone(request.timezone() == null || request.timezone().isBlank()
                ? "UTC" : request.timezone());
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
        onboarding.setAdminEmail(normalizedEmail);
        onboarding.setBranchNameSnapshot(request.branchName());
        onboarding.setPlanNameSnapshot(plan.getName());
        onboarding.setAmountDue(plan.getPrice());
        onboarding.setCurrencyCode(plan.getCurrencyCode());
        onboarding.setCreatedBy(authorization.currentUserId());
        onboarding.setCreatedAt(now);
        onboarding.setUpdatedAt(now);

        // Check if organization-level subscription already covers this branch (FLOW-01 compatibility).
        boolean orgSubscriptionCovers = subscriptionRepository
                .existsByOrganizationIdAndBranchIdIsNullAndStatusIn(organizationId, LIVE_SUBSCRIPTION_STATUSES);
        if (orgSubscriptionCovers) {
            // Activate immediately: the paid organization subscription covers this branch.
            onboarding.setStatus(BranchOnboarding.STATUS_ACTIVATED);
            onboarding.setActivatedAt(now);
            branch.setStatus(STATUS_ACTIVE);
            branchRepository.save(branch);
            subscription.setStatus("ACTIVE");
            subscription.setCurrentPeriodStart(now);
            subscription.setCurrentPeriodEnd(now.plusSeconds(30L * 24 * 3600));
            subscription.setUpdatedAt(now);
            subscriptionRepository.save(subscription);
        } else {
            onboarding.setStatus(BranchOnboarding.STATUS_PENDING_PAYMENT);
        }

        BranchOnboarding saved = repository.save(onboarding);

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "BRANCH_ONBOARDING_CREATED", "BranchOnboarding", saved.getId())
                .withOrganization(organizationId).withSnapshot(null,
                        Map.of("branchId", savedBranch.getId(), "planId", plan.getId(),
                                "adminEmail", normalizedEmail, "status", saved.getStatus())));

        return toResponse(saved);
    }

    // ------------------------------------------------------------------ Page 05/06: Payment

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
    public BranchOnboardingInvitationStatusResponse sendInvitation(UUID onboardingId) {
        authorization.requireRole("HOSPITAL_OWNER");
        BranchOnboarding onboarding = requireOwnedOnboardingForUpdate(onboardingId);

        if (onboarding.isInvitationUnlocked()) {
            // Check if invitation already sent.
            if (onboarding.getInvitationId() != null) {
                return invitationStatus(onboarding); // Return existing status; no duplicates.
            }
        }

        if (!BranchOnboarding.STATUS_ACTIVATED.equals(onboarding.getStatus())) {
            throw new BusinessValidationException("INVITATION_LOCKED",
                    "Invitation is locked until payment is verified and the subscription is activated");
        }

        // Derive recipient from the saved onboarding record — never from client input.
        String savedEmail = onboarding.getAdminEmail();

        // Create invitation via existing invitation service (owner-issued, branch-pinned).
        HospitalOwnerInvitationRequest request = new HospitalOwnerInvitationRequest(
                onboarding.getOrganizationId(),
                savedEmail,
                ROLE_HOSPITAL_ADMIN,
                onboarding.getBranchId());
        HospitalOwnerInvitationResponse invitation = invitationService.create(request);

        // Link invitation to onboarding.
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
                onboarding.getCreatedAt(),
                onboarding.getUpdatedAt());
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new BusinessValidationException("EMAIL_REQUIRED", "Admin email is required");
        }
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
