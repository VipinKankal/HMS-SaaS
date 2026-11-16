package com.hms.modules.subscription;

import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.notification.repository.NotificationRepository;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.subscription.service.SubscriptionActivationRequestService;
import com.hms.modules.user.entity.UserBranch;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.security.AuthorizationService;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionActivationRequestServiceTest {

    @Mock
    private SubscriptionRepository subscriptions;
    @Mock
    private UserBranchRepository userBranches;
    @Mock
    private UserRoleRepository userRoles;
    @Mock
    private RoleRepository roles;
    @Mock
    private AuthorizationService authorization;
    @Mock
    private BranchOnboardingRepository onboardings;
    @Mock
    private PlanRepository plans;
    @Mock
    private BranchRepository branches;
    @Mock
    private NotificationEventPublisher notificationPublisher;
    @Mock
    private NotificationRepository notifications;

    private UUID organizationId = UUID.randomUUID();
    private UUID branchId = UUID.randomUUID();
    private UUID planId = UUID.randomUUID();
    private UUID userId = UUID.randomUUID();
    private UUID subscriptionId = UUID.randomUUID();
    private Instant now = Instant.parse("2026-11-09T00:00:00Z");

    private SubscriptionActivationRequestService service() {
        return new SubscriptionActivationRequestService(
                subscriptions, userBranches, userRoles, roles, authorization,
                onboardings, plans, branches, notificationPublisher, notifications);
    }

    private void oneActiveBranch() {
        UserBranch userBranch = new UserBranch();
        userBranch.setOrganizationId(organizationId);
        userBranch.setBranchId(branchId);
        userBranch.setStatus("ACTIVE");
        when(userBranches.findByUserIdAndStatus(userId, "ACTIVE")).thenReturn(List.of(userBranch));
        when(roles.findFirstByOrganizationIdAndCode(organizationId, "HOSPITAL_ADMIN"))
                .thenReturn(Optional.empty());
    }

    @Test
    void activateIgnoresNullUserOrOrganization() {
        service().activateProvisionedSubscriptionsForFirstAdminLogin(null, organizationId);
        service().activateProvisionedSubscriptionsForFirstAdminLogin(userId, null);
        verify(subscriptions, never()).findByOrganizationIdOrderByCreatedAtDesc(any());
    }

    @Test
    void loginNotificationCheckSkipsSubscriptionsWithoutActivationWorkflow() {
        Subscription legacy = new Subscription();
        legacy.setStatus("PENDING");
        when(subscriptions.findByOrganizationIdOrderByCreatedAtDesc(organizationId))
                .thenReturn(List.of(legacy));

        service().ensureProvisionedAdminInviteNotifications(userId, organizationId);

        verify(onboardings, never()).findBySubscriptionId(any());
    }

    @Test
    void activateIgnoresUserWithoutExactlyOneBranch() {
        when(userBranches.findByUserIdAndStatus(userId, "ACTIVE")).thenReturn(List.of());
        when(roles.findFirstByOrganizationIdAndCode(organizationId, "HOSPITAL_ADMIN"))
                .thenReturn(Optional.empty());

        service().activateProvisionedSubscriptionsForFirstAdminLogin(userId, organizationId);

        verify(subscriptions, never()).findByOrganizationIdOrderByCreatedAtDesc(any());
    }

    @Test
    void activateIgnoresUserWithMoreThanOneBranch() {
        UserBranch b1 = new UserBranch(); b1.setOrganizationId(organizationId); b1.setBranchId(branchId); b1.setStatus("ACTIVE");
        UserBranch b2 = new UserBranch(); b2.setOrganizationId(organizationId); b2.setBranchId(UUID.randomUUID()); b2.setStatus("ACTIVE");
        when(userBranches.findByUserIdAndStatus(userId, "ACTIVE")).thenReturn(List.of(b1, b2));
        when(roles.findFirstByOrganizationIdAndCode(organizationId, "HOSPITAL_ADMIN"))
                .thenReturn(Optional.empty());

        service().activateProvisionedSubscriptionsForFirstAdminLogin(userId, organizationId);

        verify(subscriptions, never()).findByOrganizationIdOrderByCreatedAtDesc(any());
    }

    @Test
    void activateSkipsNonPendingOrWrongWorkflowSubscription() {
        oneActiveBranch();
        Subscription notPending = new Subscription();
        notPending.setId(subscriptionId);
        notPending.setOrganizationId(organizationId);
        notPending.setBranchId(branchId);
        notPending.setPlanId(planId);
        notPending.setStatus("ACTIVE");
        notPending.setActivationWorkflow("HOSPITAL_PROVISIONING_ADMIN_LOGIN");
        notPending.setCurrentPeriodStart(null);

        Subscription wrongWorkflow = new Subscription();
        wrongWorkflow.setId(UUID.randomUUID());
        wrongWorkflow.setOrganizationId(organizationId);
        wrongWorkflow.setBranchId(branchId);
        wrongWorkflow.setPlanId(planId);
        wrongWorkflow.setStatus("PENDING");
        wrongWorkflow.setActivationWorkflow("OTHER_WORKFLOW");
        wrongWorkflow.setCurrentPeriodStart(null);

        when(subscriptions.findByOrganizationIdOrderByCreatedAtDesc(organizationId))
                .thenReturn(List.of(notPending, wrongWorkflow));

        service().activateProvisionedSubscriptionsForFirstAdminLogin(userId, organizationId);

        verify(subscriptions, never()).findForUpdate(any());
        verify(subscriptions, never()).save(any());
        verify(notificationPublisher, never()).publish(any(NotificationEvent.class));
    }

    @Test
    void activateProvisionsFirstAdminSubscriptionExactlyOnce() {
        oneActiveBranch();
        Subscription subscription = new Subscription();
        subscription.setId(subscriptionId);
        subscription.setOrganizationId(organizationId);
        subscription.setBranchId(branchId);
        subscription.setPlanId(planId);
        subscription.setStatus("PENDING");
        subscription.setActivationWorkflow("HOSPITAL_PROVISIONING_ADMIN_LOGIN");
        subscription.setCurrentPeriodStart(null);

        BranchOnboarding onboarding = new BranchOnboarding();
        onboarding.setId(UUID.randomUUID());
        onboarding.setSubscriptionId(subscriptionId);
        onboarding.setBranchId(branchId);
        onboarding.setStatus(BranchOnboarding.STATUS_INVITED);
        onboarding.setOnboardingStatus("IN_PROGRESS");
        onboarding.setClientInterestStatus("INTERESTED");
        onboarding.setReviewedAt(now);
        onboarding.setInvitationId(UUID.randomUUID());
        onboarding.setCreatedBy(userId);

        Plan plan = new Plan();
        plan.setBillingCycle("MONTHLY");

        Branch branch = new Branch();
        branch.setStatus("ACTIVE");

        when(subscriptions.findByOrganizationIdOrderByCreatedAtDesc(organizationId))
                .thenReturn(List.of(subscription));
        when(subscriptions.findForUpdate(subscriptionId)).thenReturn(Optional.of(subscription));
        when(onboardings.findBySubscriptionId(subscriptionId)).thenReturn(Optional.of(onboarding));
        when(plans.findById(planId)).thenReturn(Optional.of(plan));
        when(branches.findById(branchId)).thenReturn(Optional.of(branch));
        when(subscriptions.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(onboardings.save(any(BranchOnboarding.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(branches.save(any(Branch.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service().activateProvisionedSubscriptionsForFirstAdminLogin(userId, organizationId);

        assertThat(subscription.getStatus()).isEqualTo("ACTIVE");
        assertThat(subscription.getCurrentPeriodStart()).isNotNull();
        assertThat(subscription.getCurrentPeriodEnd()).isAfter(subscription.getCurrentPeriodStart());
        verify(subscriptions).save(subscription);
        verify(onboardings).save(onboarding);
        verify(branches).save(branch);
        verify(notificationPublisher).publish(any(NotificationEvent.class));
    }

    @Test
    void activateDoesNotReactivateAlreadyStartedSubscription() {
        oneActiveBranch();
        Subscription started = new Subscription();
        started.setId(subscriptionId);
        started.setOrganizationId(organizationId);
        started.setBranchId(branchId);
        started.setPlanId(planId);
        started.setStatus("PENDING");
        started.setActivationWorkflow("HOSPITAL_PROVISIONING_ADMIN_LOGIN");
        started.setCurrentPeriodStart(now.minusSeconds(1));

        when(subscriptions.findByOrganizationIdOrderByCreatedAtDesc(organizationId))
                .thenReturn(List.of(started));
        when(subscriptions.findForUpdate(subscriptionId)).thenReturn(Optional.of(started));

        service().activateProvisionedSubscriptionsForFirstAdminLogin(userId, organizationId);

        verify(subscriptions, never()).save(any());
        verify(notificationPublisher, never()).publish(any(NotificationEvent.class));
    }

    @Test
    void currentAdminAccessRejectsNonAdmin() {
        org.mockito.Mockito.doThrow(new com.hms.common.exception.AuthorizationException("ACCESS_DENIED", "Missing required role: HOSPITAL_ADMIN"))
                .when(authorization).requireRole("HOSPITAL_ADMIN");

        assertThatThrownBy(() -> service().currentAdminAccess())
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
    }
}
