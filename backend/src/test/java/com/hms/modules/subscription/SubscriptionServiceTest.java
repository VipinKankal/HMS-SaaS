package com.hms.modules.subscription;

import com.hms.modules.subscription.policy.SubscriptionStateTransitionPolicy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.subscription.dto.request.SubscriptionRequest;
import com.hms.modules.subscription.dto.response.SubscriptionResponse;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.subscription.service.SubscriptionService;
import com.hms.common.code.DisplayCodeService;
@ExtendWith(MockitoExtension.class)
class SubscriptionServiceTest {
    @Mock private com.hms.security.PlatformAccessService access;
    @Mock private com.hms.modules.audit.service.AuditService audit;
    @Mock private DisplayCodeService displayCodes;

    @Mock
    private SubscriptionRepository repository;

    @Mock
    private PlanRepository planRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    private SubscriptionService service;

    @BeforeEach
    void setUp() {
        service = new SubscriptionService(repository, planRepository,
                mock(com.hms.roles.superadmin.addons.repository.AddOnRepository.class),
                mock(com.hms.roles.superadmin.addons.repository.AddOnAssignmentRepository.class), organizationRepository,
                new SubscriptionStateTransitionPolicy(), access, audit, displayCodes);
    }

    @Test
    void createSnapshotsPricingFromPlan() {
        UUID planId = UUID.randomUUID();
        Plan plan = mock(Plan.class);
        when(plan.getId()).thenReturn(planId);
        when(plan.getPrice()).thenReturn(new BigDecimal("199.0000"));
        when(plan.getCurrencyCode()).thenReturn("USD");
        when(plan.getTrialDays()).thenReturn(14);
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        when(repository.save(any(Subscription.class))).thenAnswer(invocation -> {
            Subscription entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        SubscriptionResponse response = service.create(new SubscriptionRequest(
                UUID.randomUUID(), UUID.randomUUID(), planId, "TRIAL",
                null, null, null, null, null, null));

        assertThat(response.id()).isNotNull();
        assertThat(response.planId()).isEqualTo(planId);
        assertThat(response.status()).isEqualTo("TRIAL");
        assertThat(response.priceSnapshot()).isEqualByComparingTo("199.0000");
        assertThat(response.currencyCode()).isEqualTo("USD");
        assertThat(response.startAt()).isNotNull();
        assertThat(response.trialEndAt()).isNotNull();
    }

    @Test
    void createOrganizationLevelSubscriptionLeavesBranchUnset() {
        UUID planId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        Plan plan = mock(Plan.class);
        when(plan.getId()).thenReturn(planId);
        when(plan.getPrice()).thenReturn(new BigDecimal("99.0000"));
        when(plan.getCurrencyCode()).thenReturn("INR");
        when(plan.getTrialDays()).thenReturn(0);
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        when(repository.save(any(Subscription.class))).thenAnswer(invocation -> {
            Subscription entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        SubscriptionResponse response = service.create(new SubscriptionRequest(
                organizationId, null, planId, "TRIAL",
                null, null, null, null, null, null));

        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.branchId()).isNull();
        assertThat(response.status()).isEqualTo("TRIAL");
        verify(access, never()).requireBranch(any(), any());
    }

    @Test
    void createBranchLevelSubscriptionValidatesBranch() {
        UUID planId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Plan plan = mock(Plan.class);
        when(plan.getId()).thenReturn(planId);
        when(plan.getPrice()).thenReturn(new BigDecimal("99.0000"));
        when(plan.getCurrencyCode()).thenReturn("INR");
        when(plan.getTrialDays()).thenReturn(0);
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        when(repository.save(any(Subscription.class))).thenAnswer(invocation -> {
            Subscription entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        SubscriptionResponse response = service.create(new SubscriptionRequest(
                organizationId, branchId, planId, "TRIAL",
                null, null, null, null, null, null));

        assertThat(response.branchId()).isEqualTo(branchId);
        verify(access).requireBranch(organizationId, branchId);
    }

    @Test
    void createRejectsDuplicateOrganizationLevelLiveSubscription() {
        UUID organizationId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        Plan plan = mock(Plan.class);
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        when(repository.existsByOrganizationIdAndBranchIdIsNullAndStatusIn(
                organizationId, java.util.Set.of("TRIAL", "ACTIVE"))).thenReturn(true);

        assertThatThrownBy(() -> service.create(new SubscriptionRequest(
                organizationId, null, planId, "TRIAL", null, null, null, null, null, null)))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .satisfies(error -> assertThat(((com.hms.common.exception.BusinessValidationException) error).getCode())
                        .isEqualTo("SUBSCRIPTION_ALREADY_ACTIVE"));
    }

    @Test
    void createThrowsResourceNotFoundWhenPlanMissing() {
        UUID planId = UUID.randomUUID();
        when(planRepository.findById(planId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new SubscriptionRequest(
                UUID.randomUUID(), UUID.randomUUID(), planId, "TRIAL",
                null, null, null, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PLAN_NOT_FOUND"));
    }

    @Test
    void transitionToCancelledStampsCancelledAt() {
        UUID id = UUID.randomUUID();
        Subscription subscription = new Subscription();
        subscription.setId(id);
        subscription.setStatus("ACTIVE");
        when(repository.findForUpdate(id)).thenReturn(Optional.of(subscription));
        when(repository.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SubscriptionResponse response = service.transitionStatus(id, "CANCELLED");

        assertThat(response.status()).isEqualTo("CANCELLED");
        assertThat(response.cancelledAt()).isNotNull();
        assertThat(response.updatedAt()).isNotNull();
    }

    @Test
    void transitionRejectsInvalidStateChange() {
        UUID id = UUID.randomUUID();
        Subscription subscription = new Subscription();
        subscription.setId(id);
        subscription.setStatus("CANCELLED");
        when(repository.findForUpdate(id)).thenReturn(Optional.of(subscription));

        assertThatThrownBy(() -> service.transitionStatus(id, "ACTIVE"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void expiredReactivationStartsANewBillingPeriod() {
        UUID id = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        Subscription subscription = new Subscription();
        subscription.setId(id);
        subscription.setPlanId(planId);
        subscription.setStatus("EXPIRED");
        Plan plan = mock(Plan.class);
        when(plan.getBillingCycle()).thenReturn("MONTHLY");
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        when(repository.findForUpdate(id)).thenReturn(Optional.of(subscription));
        when(repository.save(subscription)).thenReturn(subscription);

        SubscriptionResponse response = service.transitionStatus(id, "ACTIVE");

        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.currentPeriodStart()).isNotNull();
        assertThat(response.currentPeriodEnd()).isAfter(response.currentPeriodStart());
    }

    @Test
    void listByCompanyIdResolvesOrganizationsAndFilters() {
        UUID companyId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(orgId);
        when(organizationRepository.findByCompanyIdOrderByNameAsc(companyId)).thenReturn(List.of(organization));
        when(repository.findByOrganizationIdIn(anyCollection(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(companyId, null, null, 0, 20);

        verify(organizationRepository).findByCompanyIdOrderByNameAsc(companyId);
        verify(repository).findByOrganizationIdIn(anyCollection(), any(Pageable.class));
    }

    @Test
    void getThrowsResourceNotFoundWhenSubscriptionMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("SUBSCRIPTION_NOT_FOUND"));
    }
}
