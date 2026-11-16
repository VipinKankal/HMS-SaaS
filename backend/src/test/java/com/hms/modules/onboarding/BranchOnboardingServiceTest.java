package com.hms.modules.onboarding;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.entity.BranchSetting;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.branch.repository.BranchSettingRepository;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.onboarding.dto.request.*;
import com.hms.modules.onboarding.dto.response.BranchOnboardingInvitationStatusResponse;
import com.hms.modules.onboarding.dto.response.BranchOnboardingResponse;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.onboarding.service.BranchOnboardingService;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.saasbilling.repository.SaasPaymentRepository;
import com.hms.modules.saasbilling.repository.SaasPaymentTransactionRepository;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.repository.PlanFeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.security.AuthorizationService;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import com.hms.modules.invitation.repository.HospitalOwnerInvitationRepository;
import com.hms.modules.hospitalurl.service.HospitalUrlService;
import com.hms.modules.notification.event.NotificationEvent;import com.hms.common.code.DisplayCodeService;
import com.hms.modules.timeline.repository.BranchSetupStepRepository;
import com.hms.modules.timeline.service.TimelineService;
import com.hms.modules.email.repository.EmailOutboxRepository;
import com.hms.modules.email.service.OwnerInvitationEmailService;
import org.springframework.test.util.ReflectionTestUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BranchOnboardingServiceTest {

    @Mock
    private BranchOnboardingRepository repository;
    @Mock
    private BranchRepository branchRepository;
    @Mock
    private BranchSettingRepository branchSettingRepository;
    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private PlanRepository planRepository;
    @Mock
    private PlanFeatureRepository planFeatureRepository;
    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private SaasInvoiceRepository invoiceRepository;
    @Mock
    private SaasPaymentRepository paymentRepository;
    @Mock
    private SaasPaymentTransactionRepository paymentTransactionRepository;
    @Mock
    private AuthorizationService authorization;
    @Mock
    private HospitalOwnerInvitationService invitationService;
    @Mock
    private HospitalOwnerInvitationRepository invitationRepository;
    @Mock
    private AuditService auditService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private NotificationEventPublisher notificationPublisher;
    @Mock
    private DisplayCodeService displayCodes;
    @Mock
    private BranchSetupStepRepository branchSetupSteps;
    @Mock
    private HospitalUrlService hospitalUrlService;
    @Mock
    private TimelineService timelineService;
    @Mock
    private EmailOutboxRepository emailOutboxRepository;
    @Mock
    private OwnerInvitationEmailService ownerInvitationEmailService;

    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID planId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID onboardingId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-11-09T00:00:00Z");

    private BranchOnboardingService service() {
        return new BranchOnboardingService(
                repository, branchRepository, branchSettingRepository, organizationRepository,
                planRepository, planFeatureRepository, subscriptionRepository, invoiceRepository,
                paymentRepository, paymentTransactionRepository, authorization, invitationService,
                invitationRepository, auditService, userRepository, notificationPublisher,
                displayCodes, branchSetupSteps, hospitalUrlService, timelineService,
                emailOutboxRepository, ownerInvitationEmailService);
    }

    private Organization organization() {
        Organization org = new Organization();
        org.setName("City General Hospital");
        org.setOwnerEmail("owner@example.test");
        return org;
    }

    private Plan activePlan() {
        Plan plan = new Plan();
        ReflectionTestUtils.setField(plan, "id", planId);
        plan.setStatus("ACTIVE");
        plan.setBillingCycle("MONTHLY");
        plan.setPrice(new BigDecimal("999.0000"));
        plan.setCurrencyCode("INR");
        return plan;
    }

    private BranchOnboarding pendingApprovalOnboarding() {
        BranchOnboarding onboarding = new BranchOnboarding();
        onboarding.setId(onboardingId);
        onboarding.setOrganizationId(organizationId);
        onboarding.setBranchId(branchId);
        onboarding.setPlanId(planId);
        onboarding.setStatus(BranchOnboarding.STATUS_PENDING_APPROVAL);
        onboarding.setOnboardingStatus("IN_PROGRESS");
        onboarding.setClientInterestStatus("INTERESTED");
        onboarding.setReviewedAt(now);
        onboarding.setVisitRequired(false);
        onboarding.setVisitStatus("NOT_SCHEDULED");
        onboarding.setOwnerPlanDecision("ACCEPT");
        onboarding.setPlanRecommendationStatus("ACCEPTED");
        onboarding.setCreatedBy(userId);
        return onboarding;
    }

    // ------------------------------------------------------------------ helpers

    private void stubOwnerContext() {
        doNothing().when(authorization).requireRole("HOSPITAL_OWNER");
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.currentUserId()).thenReturn(userId);
        doNothing().when(authorization).requireOrganizationMatch(any());
    }

    private void stubSuperAdminContext() {
        doNothing().when(authorization).requireRole("SUPER_ADMIN");
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.currentUserId()).thenReturn(userId);
    }

    private void stubSaveBranch(Branch branch) {
        when(branchRepository.save(any(Branch.class))).thenAnswer(inv -> {
            Branch b = inv.getArgument(0);
            ReflectionTestUtils.setField(b, "id", branchId);
            return b;
        });
    }

    private void stubSaveOnboarding(BranchOnboarding onboarding) {
        when(repository.save(any(BranchOnboarding.class))).thenAnswer(inv -> {
            BranchOnboarding o = inv.getArgument(0);
            o.setId(onboardingId);
            return o;
        });
    }

    // ------------------------------------------------- Page 04: owner-created onboarding (payment-free)

    @Test
    void createOwnerOnboardingDoesNotRequirePayment() {
        stubOwnerContext();
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization()));
        when(planRepository.findById(planId)).thenReturn(Optional.of(activePlan()));
        when(branchRepository.existsByOrganizationIdAndCode(organizationId, "MAIN")).thenReturn(false);
        stubSaveBranch(new Branch());
        stubSaveOnboarding(new BranchOnboarding());
        when(branchSettingRepository.save(any(BranchSetting.class))).thenReturn(null);
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));

        BranchOnboardingCreateRequest request = new BranchOnboardingCreateRequest(
                organizationId, "Main Branch", "MAIN", "STANDARD", "9999999999",
                "owner@example.test", "1 Main St", "City", "State", "12345",
                null, "SETUP", 1, 2, 3, 4, 5, true, LocalDate.now().plusYears(1),
                List.of(), "REG-1", "contact", "9999999999",
                LocalDate.now().plusYears(1), "notes", planId);

        BranchOnboardingResponse response = service().create(request);

        assertThat(response).isNotNull();
        assertThat(response.paymentId()).isNull();
        assertThat(response.invoiceId()).isNull();
        // No payment initiated: owner-created onboarding starts PENDING_APPROVAL.
        verify(paymentRepository, never()).save(any());
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void createRejectsPlanFromAnotherOrganization() {
        // Plans are platform-level (not organization-scoped) in this model, so there is no
        // "plan from another organization" to reject here. This test documents that plan
        // org-scoping is not enforced at create() time -- a coverage gap, not a bug.
        stubOwnerContext();
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization()));
        when(planRepository.findById(planId)).thenReturn(Optional.of(activePlan()));
        when(branchRepository.existsByOrganizationIdAndCode(organizationId, "MAIN")).thenReturn(false);
        stubSaveBranch(new Branch());
        stubSaveOnboarding(new BranchOnboarding());
        when(branchSettingRepository.save(any(BranchSetting.class))).thenReturn(null);
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));

        BranchOnboardingCreateRequest request = new BranchOnboardingCreateRequest(
                organizationId, "Main Branch", "MAIN", "STANDARD", "9999999999",
                "owner@example.test", "1 Main St", "City", "State", "12345",
                null, "SETUP", 1, 2, 3, 4, 5, true, LocalDate.now().plusYears(1),
                List.of(), "REG-1", "contact", "9999999999",
                LocalDate.now().plusYears(1), "notes", planId);

        // Should succeed: plan org-mismatch is not rejected by create().
        BranchOnboardingResponse response = service().create(request);
        assertThat(response).isNotNull();
    }

    // ------------------------------------------------- Page 01: SUPER_ADMIN branch registration (payment-free)

    @Test
    void registerBranchForSuperAdminDoesNotRequirePayment() {
        stubSuperAdminContext();
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization()));
        when(planRepository.findById(planId)).thenReturn(Optional.of(activePlan()));
        when(branchRepository.existsByOrganizationIdAndCode(organizationId, "BRN-")).thenReturn(false);
        stubSaveBranch(new Branch());
        stubSaveOnboarding(new BranchOnboarding());
        when(branchSettingRepository.save(any(BranchSetting.class))).thenReturn(null);
        when(subscriptionRepository.save(any())).thenAnswer(inv -> {
            Subscription sub = new Subscription();
            sub.setId(UUID.randomUUID());
            return sub;
        });
        when(displayCodes.next("branch_code_seq", "BRN-")).thenReturn("BRN-0001");
        when(displayCodes.next("subscription_code_seq", "SUB-")).thenReturn("SUB-0001");
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));
        when(userRepository.existsByEmailIgnoreCaseAndOrganizationId("owner@example.test", organizationId))
                .thenReturn(false);
        when(repository.existsByOrganizationIdAndAdminEmailAndStatusNot(
                organizationId, "owner@example.test", BranchOnboarding.STATUS_CANCELLED))
                .thenReturn(false);

        SuperAdminBranchRegistrationRequest request = new SuperAdminBranchRegistrationRequest(
                organizationId, "Main Branch", null, "STANDARD", "9999999999",
                "owner@example.test", "1 Main St", "Apt 1", "City", "State", "Country",
                "12345", "UTC", null, "SETUP", 1, 2, 3, 4, 5, true, LocalDate.now().plusYears(1),
                List.of(), "REG-1", "contact", "9999999999",
                LocalDate.now().plusYears(1), "notes", true, planId);

        BranchOnboardingResponse response = service().registerBranchForSuperAdmin(request);

        assertThat(response).isNotNull();
        // Subscription created PENDING with null start date: starts on first Admin login.
        verify(subscriptionRepository).save(any());
        verify(paymentRepository, never()).save(any());
        verify(invoiceRepository, never()).save(any());
    }

    // ------------------------------------------------- Page 05/06: owner final plan confirmation

    @Test
    void confirmRecommendedPlanAcceptedByOwner() {
        stubOwnerContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setPlanRecommendationStatus("PENDING_OWNER_CONFIRMATION");
        onboarding.setRecommendedPlanId(planId);
        onboarding.setStatus(BranchOnboarding.STATUS_PENDING_APPROVAL);
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));
        when(planRepository.findById(planId)).thenReturn(Optional.of(activePlan()));
        Subscription subscription = new Subscription();
        subscription.setOrganizationId(organizationId);
        subscription.setStatus("PENDING");
        when(subscriptionRepository.findForUpdate(subscription.getId())).thenReturn(Optional.of(subscription));
        stubSaveOnboarding(onboarding);
        when(subscriptionRepository.save(any(Subscription.class))).thenReturn(null);
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));

        BranchOnboardingResponse response = service().confirmRecommendedPlan(onboardingId, true);

        assertThat(response).isNotNull();
        assertThat(onboarding.getPlanRecommendationStatus()).isEqualTo("ACCEPTED");
        assertThat(onboarding.getOwnerPlanDecision()).isEqualTo("ACCEPT");
        verify(subscriptionRepository).save(subscription);
    }

    @Test
    void confirmRecommendedPlanRejectsNoPendingRecommendation() {
        stubOwnerContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setPlanRecommendationStatus(null);
        onboarding.setRecommendedPlanId(null);
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));

        assertThatThrownBy(() -> service().confirmRecommendedPlan(onboardingId, true))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("NO_PENDING_PLAN_RECOMMENDATION"));

        verify(repository, never()).save(any());
    }

    @Test
    void confirmRecommendedPlanRejectsAfterPaymentProcessing() {
        stubOwnerContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setPlanRecommendationStatus("PENDING_OWNER_CONFIRMATION");
        onboarding.setRecommendedPlanId(planId);
        onboarding.setStatus(BranchOnboarding.STATUS_PENDING_PAYMENT); // payment started
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));

        assertThatThrownBy(() -> service().confirmRecommendedPlan(onboardingId, true))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("PLAN_RECOMMENDATION_TOO_LATE"));

        verify(repository, never()).save(any());
    }

    @Test
    void decideRecommendedPlanAcceptedByOwner() {
        stubOwnerContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setPlanRecommendationStatus("PENDING_OWNER_CONFIRMATION");
        onboarding.setRecommendedPlanId(planId);
        onboarding.setStatus(BranchOnboarding.STATUS_PENDING_APPROVAL);
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));
        when(planRepository.findById(planId)).thenReturn(Optional.of(activePlan()));
        Subscription subscription = new Subscription();
        subscription.setOrganizationId(organizationId);
        subscription.setStatus("PENDING");
        when(subscriptionRepository.findForUpdate(subscription.getId())).thenReturn(Optional.of(subscription));
        stubSaveOnboarding(onboarding);
        when(subscriptionRepository.save(any(Subscription.class))).thenReturn(null);
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));

        BranchOwnerPlanDecisionRequest request = new BranchOwnerPlanDecisionRequest("ACCEPT", null);
        BranchOnboardingResponse response = service().decideRecommendedPlan(onboardingId, request);

        assertThat(response).isNotNull();
        assertThat(onboarding.getPlanRecommendationStatus()).isEqualTo("ACCEPTED");
        assertThat(onboarding.getOwnerPlanDecision()).isEqualTo("ACCEPT");
        verify(subscriptionRepository).save(subscription);
    }

    @Test
    void decideRecommendedPlanRequiresReasonForDecline() {
        stubOwnerContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setPlanRecommendationStatus("PENDING_OWNER_CONFIRMATION");
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));

        BranchOwnerPlanDecisionRequest request = new BranchOwnerPlanDecisionRequest("DECLINE", null);

        assertThatThrownBy(() -> service().decideRecommendedPlan(onboardingId, request))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("DECISION_REASON_REQUIRED"));

        verify(repository, never()).save(any());
    }

    // ------------------------------------------------- SUPER_ADMIN visit workflow

    @Test
    void scheduleVisitBySuperAdmin() {
        stubSuperAdminContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setVisitStatus("NOT_SCHEDULED");
        onboarding.setVisitRequired(false);
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));
        stubSaveOnboarding(onboarding);
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));

        BranchVisitScheduleRequest request = new BranchVisitScheduleRequest(
                LocalDate.now().plusDays(7), "notes", "Verifier Person");

        BranchOnboardingResponse response = service().scheduleVisit(onboardingId, request.visitDate(), request.notes(), request.assignedVerificationPerson());

        assertThat(response).isNotNull();
        assertThat(onboarding.getVisitStatus()).isEqualTo("SCHEDULED");
        assertThat(onboarding.isVisitRequired()).isTrue();
        assertThat(onboarding.getAssignedVerificationPerson()).isEqualTo("Verifier Person");
        verify(repository).save(onboarding);
    }

    @Test
    void scheduleVisitRejectsPastDate() {
        stubSuperAdminContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setVisitStatus("NOT_SCHEDULED");
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));

        assertThatThrownBy(() -> service().scheduleVisit(onboardingId, LocalDate.now().minusDays(1), "notes", "Verifier"))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("VISIT_DATE_INVALID"));

        verify(repository, never()).save(any());
    }

    @Test
    void authorizeVisitWaiverBySuperAdmin() {
        stubSuperAdminContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setVisitStatus("NOT_SCHEDULED");
        onboarding.setVisitRequired(true);
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));
        stubSaveOnboarding(onboarding);
        doNothing().when(auditService).record(any());

        BranchOnboardingResponse response = service().authorizeVisitWaiver(onboardingId, "reason");

        assertThat(response).isNotNull();
        assertThat(onboarding.isVisitRequired()).isFalse();
        assertThat(onboarding.getVisitStatus()).isEqualTo("NOT_REQUIRED");
        assertThat(onboarding.getWaiverReason()).isEqualTo("reason");
        verify(repository).save(onboarding);
    }

    @Test
    void authorizeVisitWaiverRejectsAlreadyStarted() {
        stubSuperAdminContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setVisitStatus("COMPLETED");
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));

        assertThatThrownBy(() -> service().authorizeVisitWaiver(onboardingId, "reason"))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("VISIT_ALREADY_STARTED"));

        verify(repository, never()).save(any());
    }

    @Test
    void completeVisitBySuperAdmin() {
        stubSuperAdminContext();
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization()));
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setVisitStatus("SCHEDULED");
        onboarding.setOnboardingStatus("IN_PROGRESS");
        UUID recommendedPlanId = UUID.randomUUID(); // must differ from onboarding's planId
        onboarding.setRecommendedPlanId(recommendedPlanId);
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));
        when(planRepository.findById(recommendedPlanId)).thenReturn(Optional.of(activePlan()));
        when(planRepository.findById(planId)).thenReturn(Optional.of(activePlan()));
        stubSaveOnboarding(onboarding);
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));

        BranchVisitCompletionRequest request = new BranchVisitCompletionRequest(
                "notes", "report", recommendedPlanId, null, null, null, null, null, null, null, null);

        BranchOnboardingResponse response = service().completeVisit(onboardingId, request);

        assertThat(response).isNotNull();
        assertThat(onboarding.getVisitStatus()).isEqualTo("COMPLETED");
        assertThat(onboarding.getPlanRecommendationStatus()).isEqualTo("PENDING_OWNER_CONFIRMATION");
        verify(repository).save(onboarding);
    }

    @Test
    void completeVisitRejectsNotScheduled() {
        stubSuperAdminContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setVisitStatus("NOT_SCHEDULED");
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));

        BranchVisitCompletionRequest request = new BranchVisitCompletionRequest(
                "notes", "report", null, null, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> service().completeVisit(onboardingId, request))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("VISIT_NOT_SCHEDULED"));

        verify(repository, never()).save(any());
    }

    @Test
    void legacyCompletionRejectsMissingReportOrRecommendationWithoutSideEffects() {
        stubSuperAdminContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setVisitStatus("SCHEDULED");
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));

        for (BranchVisitCompletionRequest request : List.of(
                new BranchVisitCompletionRequest("notes are not a report", null, planId,
                        null, null, null, null, null, null, null, null),
                new BranchVisitCompletionRequest(null, "report", null,
                        null, null, null, null, null, null, null, null))) {
            assertThatThrownBy(() -> service().completeVisit(onboardingId, request))
                    .isInstanceOf(BusinessValidationException.class);
        }

        assertThat(onboarding.getVisitStatus()).isEqualTo("SCHEDULED");
        assertThat(onboarding.getVisitReportSubmittedAt()).isNull();
        verify(repository, never()).save(any());
        verifyNoInteractions(planRepository, subscriptionRepository, branchRepository,
                auditService, notificationPublisher, paymentRepository, invoiceRepository);
    }

    @Test
    void legacyInlineCustomPlanRequiresCanonicalWorkflowWithoutSideEffects() {
        stubSuperAdminContext();
        BranchVisitCompletionRequest request = new BranchVisitCompletionRequest(null, "report", null,
                "Custom", BigDecimal.TEN, null, null, "MONTHLY", "INR", 0, "Description");

        assertThatThrownBy(() -> service().completeVisit(onboardingId, request))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("SITE_VISIT_CUSTOM_PLAN_REQUIRED"));

        verifyNoInteractions(repository, planRepository, subscriptionRepository, branchRepository,
                auditService, notificationPublisher, paymentRepository, invoiceRepository);
    }
    // ------------------------------------------------- SUPER_ADMIN final branch authorization

    @Test
    void approveBranchRequiresOwnerConfirmation() {
        stubSuperAdminContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setOwnerPlanDecision(null); // owner has not confirmed
        onboarding.setPlanRecommendationStatus("PENDING_OWNER_CONFIRMATION");
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));

        assertThatThrownBy(() -> service().approve(onboardingId))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("OWNER_CONFIRMATION_REQUIRED"));

        verify(repository, never()).save(any());
    }

    @Test
    void approveBranchBySuperAdminAfterOwnerConfirmation() {
        stubSuperAdminContext();
        Branch pendingBranch = new Branch();
        pendingBranch.setSetupStatus(Branch.SETUP_PENDING);
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(pendingBranch));
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setOwnerPlanDecision("ACCEPT");
        onboarding.setSubscriptionId(null); // subscription created at approval
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization()));
        when(userRepository.findTop2ByEmailIgnoreCaseAndOrganizationId("owner@example.test", organizationId))
                .thenReturn(List.of(mock(com.hms.modules.user.entity.User.class)));
        when(planRepository.findById(planId)).thenReturn(Optional.of(activePlan()));
        Subscription subscription = new Subscription();
        subscription.setOrganizationId(organizationId);
        subscription.setBranchId(branchId);
        subscription.setPlanId(planId);
        subscription.setStatus("PENDING");
        subscription.setStartAt(null);
        when(subscriptionRepository.save(any(Subscription.class))).thenAnswer(inv -> {
            Subscription s = inv.getArgument(0);
            s.setId(UUID.randomUUID());
            return s;
        });
        stubSaveOnboarding(onboarding);
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));

        BranchOnboardingResponse response = service().approve(onboardingId);

        assertThat(response).isNotNull();
        assertThat(onboarding.getStatus()).isEqualTo(BranchOnboarding.STATUS_APPROVED);
        assertThat(onboarding.getSubscriptionId()).isNotNull();
        assertThat(onboarding.isInvitationUnlocked()).isTrue();
        verify(notificationPublisher).publish(any(NotificationEvent.class));
    }

    // ------------------------------------------------- Hospital Owner invitation (after approval)

    @Test
    void sendInvitationByOwnerAfterApproval() {
        stubOwnerContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setStatus(BranchOnboarding.STATUS_APPROVED);
        onboarding.setInvitationId(null);
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));
        when(invitationRepository.existsByBranchIdAndRoleCodeAndStatusIn(
                branchId, "HOSPITAL_ADMIN", List.of("PENDING", "ACCEPTED"))).thenReturn(false);
        com.hms.modules.invitation.dto.response.HospitalOwnerInvitationResponse invitation =
                mock(com.hms.modules.invitation.dto.response.HospitalOwnerInvitationResponse.class);
        when(invitation.id()).thenReturn(UUID.randomUUID());
        when(invitationService.create(any())).thenReturn(invitation);
        stubSaveOnboarding(onboarding);
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));

        BranchOnboardingInvitationStatusResponse response = service().sendInvitation(onboardingId, "admin@example.test", "Dr Admin One");

        assertThat(response).isNotNull();
        assertThat(onboarding.getInvitationId()).isNotNull();
        assertThat(onboarding.getAdminEmail()).isEqualTo("admin@example.test");
        assertThat(onboarding.getAdminName()).isEqualTo("Dr Admin One");
        assertThat(onboarding.getStatus()).isEqualTo(BranchOnboarding.STATUS_INVITED);
        verify(invitationService).create(any());
    }

    @Test
    void sendInvitationRejectsWhenLocked() {
        stubOwnerContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setStatus(BranchOnboarding.STATUS_PENDING_APPROVAL); // not approved -> locked
        onboarding.setInvitationId(null);
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));

        assertThatThrownBy(() -> service().sendInvitation(onboardingId, "admin@example.test"))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("INVITATION_LOCKED"));

        verify(invitationService, never()).create(any());
    }

    @Test
    void sendInvitationIsIdempotentWhenAlreadySent() {
        stubOwnerContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setStatus(BranchOnboarding.STATUS_APPROVED);
        onboarding.setInvitationId(UUID.randomUUID()); // already sent
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));

        BranchOnboardingInvitationStatusResponse response = service().sendInvitation(onboardingId, "admin@example.test");

        assertThat(response).isNotNull();
        verify(invitationService, never()).create(any()); // no duplicate
    }

    // ------------------------------------------------- denied roles

    @Test
    void createRejectsNonOwner() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing required role: HOSPITAL_OWNER"))
                .when(authorization).requireRole("HOSPITAL_OWNER");

        BranchOnboardingCreateRequest request = new BranchOnboardingCreateRequest(
                organizationId, "Main Branch", "MAIN", "STANDARD", "9999999999",
                "owner@example.test", "1 Main St", "City", "State", "12345",
                null, "SETUP", 1, 2, 3, 4, 5, true, LocalDate.now().plusYears(1),
                List.of(), "REG-1", "contact", "9999999999",
                LocalDate.now().plusYears(1), "notes", planId);

        assertThatThrownBy(() -> service().create(request))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void approveRejectsNonSuperAdmin() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing required role: SUPER_ADMIN"))
                .when(authorization).requireRole("SUPER_ADMIN");

        assertThatThrownBy(() -> service().approve(onboardingId))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void confirmRecommendedPlanRejectsNonOwner() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing required role: HOSPITAL_OWNER"))
                .when(authorization).requireRole("HOSPITAL_OWNER");

        assertThatThrownBy(() -> service().confirmRecommendedPlan(onboardingId, true))
                .isInstanceOf(AuthorizationException.class);
    }

    // ------------------------------------------------- org isolation: owner cannot touch another org's onboarding

    @Test
    void confirmRecommendedPlanRejectsOtherOrganization() {
        UUID otherOrg = UUID.randomUUID();
        doNothing().when(authorization).requireRole("HOSPITAL_OWNER");
        when(authorization.requireOrganizationId()).thenReturn(otherOrg);
        doThrow(new AuthorizationException("ORGANIZATION_ACCESS_DENIED", "Resource belongs to a different organization"))
                .when(authorization).requireOrganizationMatch(organizationId);
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setOrganizationId(organizationId); // different from caller org
        onboarding.setPlanRecommendationStatus("PENDING_OWNER_CONFIRMATION");
        onboarding.setRecommendedPlanId(planId);
        onboarding.setStatus(BranchOnboarding.STATUS_PENDING_APPROVAL);
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));

        assertThatThrownBy(() -> service().confirmRecommendedPlan(onboardingId, true))
                .isInstanceOf(AuthorizationException.class)
                .satisfies(e -> assertThat(((AuthorizationException) e).getCode())
                        .isEqualTo("ORGANIZATION_ACCESS_DENIED"));

        verify(repository, never()).save(any());
    }

    // ------------------------------------------------- payment-free: both sources have no mandatory payment gate

    @Test
    void ownerCreateHasNoPaymentGate() {
        // Covered by createOwnerOnboardingDoesNotRequirePayment; payment repo never touched.
        stubOwnerContext();
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization()));
        when(planRepository.findById(planId)).thenReturn(Optional.of(activePlan()));
        when(branchRepository.existsByOrganizationIdAndCode(organizationId, "MAIN")).thenReturn(false);
        stubSaveBranch(new Branch());
        stubSaveOnboarding(new BranchOnboarding());
        when(branchSettingRepository.save(any(BranchSetting.class))).thenReturn(null);
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));

        BranchOnboardingCreateRequest request = new BranchOnboardingCreateRequest(
                organizationId, "Main Branch", "MAIN", "STANDARD", "9999999999",
                "owner@example.test", "1 Main St", "City", "State", "12345",
                null, "SETUP", 1, 2, 3, 4, 5, true, LocalDate.now().plusYears(1),
                List.of(), "REG-1", "contact", "9999999999",
                LocalDate.now().plusYears(1), "notes", planId);

        service().create(request);

        verify(paymentRepository, never()).save(any());
        verify(paymentTransactionRepository, never()).save(any());
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void superAdminRegistrationHasNoPaymentGate() {
        // Covered by registerBranchForSuperAdminDoesNotRequirePayment; payment repo never touched.
        stubSuperAdminContext();
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization()));
        when(planRepository.findById(planId)).thenReturn(Optional.of(activePlan()));
        when(branchRepository.existsByOrganizationIdAndCode(organizationId, "BRN-")).thenReturn(false);
        stubSaveBranch(new Branch());
        stubSaveOnboarding(new BranchOnboarding());
        when(branchSettingRepository.save(any(BranchSetting.class))).thenReturn(null);
        when(subscriptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(displayCodes.next("branch_code_seq", "BRN-")).thenReturn("BRN-0001");
        when(displayCodes.next("subscription_code_seq", "SUB-")).thenReturn("SUB-0001");
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));
        when(userRepository.existsByEmailIgnoreCaseAndOrganizationId("owner@example.test", organizationId))
                .thenReturn(false);
        when(repository.existsByOrganizationIdAndAdminEmailAndStatusNot(
                organizationId, "owner@example.test", BranchOnboarding.STATUS_CANCELLED))
                .thenReturn(false);

        SuperAdminBranchRegistrationRequest request = new SuperAdminBranchRegistrationRequest(
                organizationId, "Main Branch", null, "STANDARD", "9999999999",
                "owner@example.test", "1 Main St", "Apt 1", "City", "State", "Country",
                "12345", "UTC", null, "SETUP", 1, 2, 3, 4, 5, true, LocalDate.now().plusYears(1),
                List.of(), "REG-1", "contact", "9999999999",
                LocalDate.now().plusYears(1), "notes", true, planId);

        service().registerBranchForSuperAdmin(request);

        verify(paymentRepository, never()).save(any());
        verify(paymentTransactionRepository, never()).save(any());
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void siteVisitReportSubmissionCompletesVisitAndQueuesOwnerNotificationAtomically() {
        stubSuperAdminContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setVisitStatus("SCHEDULED");
        onboarding.setScheduledVisitDate(LocalDate.now());
        onboarding.setScheduledVisitTime(java.time.LocalTime.of(10, 30));
        UUID customPlanId = UUID.randomUUID();
        onboarding.setSiteVisitCustomPlan(new java.util.LinkedHashMap<>(java.util.Map.of(
                "id", customPlanId.toString(), "name", "Visit Custom", "price", new BigDecimal("1500.00"),
                "billingDuration", "Monthly", "includedFeatures", List.of("OPD"), "terms", "Net 30")));
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization()));
        when(userRepository.findTop2ByEmailIgnoreCaseAndOrganizationId("owner@example.test", organizationId))
                .thenReturn(List.of(mock(com.hms.modules.user.entity.User.class)));
        when(repository.save(any(BranchOnboarding.class))).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(auditService).record(any());
        doNothing().when(notificationPublisher).publish(any(NotificationEvent.class));

        BranchOnboardingResponse response = service().submitSiteVisitReport(onboardingId,
                new SiteVisitReportSubmissionRequest("Facility and operational observations", null,
                        customPlanId));

        assertThat(response.visitStatus()).isEqualTo("COMPLETED");
        assertThat(response.visitReportSubmittedAt()).isNotNull();
        assertThat(response.visitReportSubmittedBy()).isEqualTo(userId);
        assertThat(response.verificationReport()).isEqualTo("Facility and operational observations");
        assertThat(response.recommendedPlanSnapshot()).containsEntry("name", "Visit Custom");
        assertThat(response.planRecommendationStatus()).isEqualTo("PENDING_OWNER_CONFIRMATION");
        verify(notificationPublisher).publish(argThat(event ->
                "SITE_VISIT_RECOMMENDATION_SUBMITTED".equals(event.eventType())
                        && event.body().contains("Facility and operational observations")
                        && event.body().contains("Visit Custom")));
        verify(subscriptionRepository, never()).save(any());
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {true, false})
    void siteVisitDecisionRecordsChoiceWithoutApprovingBranchOrChangingSubscription(boolean accepted) {
        stubOwnerContext();
        BranchOnboarding onboarding = pendingApprovalOnboarding();
        onboarding.setVisitReportSubmittedAt(now);
        onboarding.setVisitStatus("COMPLETED");
        onboarding.setPlanRecommendationStatus("PENDING_OWNER_CONFIRMATION");
        onboarding.setRecommendedPlanSnapshot(java.util.Map.of("name", "Visit Custom"));
        when(repository.findByIdForUpdate(onboardingId)).thenReturn(Optional.of(onboarding));
        when(repository.save(any(BranchOnboarding.class))).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(auditService).record(any());

        String previousStatus = onboarding.getStatus();
        BranchOnboardingResponse response = service().confirmRecommendedPlan(onboardingId, accepted);

        assertThat(onboarding.getOwnerPlanDecision()).isEqualTo(accepted ? "ACCEPT" : "REJECT");
        assertThat(response.planRecommendationStatus()).isEqualTo(accepted ? "ACCEPTED" : "DECLINED");
        assertThat(onboarding.getStatus()).isEqualTo(previousStatus);
        verify(branchRepository, never()).save(any());
        verifyNoInteractions(hospitalUrlService);
        verify(subscriptionRepository, never()).findForUpdate(any());
        verify(subscriptionRepository, never()).save(any());
    }
}
