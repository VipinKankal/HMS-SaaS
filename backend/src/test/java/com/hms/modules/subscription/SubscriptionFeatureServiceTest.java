package com.hms.modules.subscription;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.BusinessRuleException;
import com.hms.security.AuthorizationService;
import com.hms.roles.superadmin.company.entity.Company;
import com.hms.modules.organization.entity.Organization;
import com.hms.roles.superadmin.features.entity.Feature;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.entity.PlanFeature;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.roles.superadmin.features.repository.FeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanFeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.subscription.service.SubscriptionFeatureService;
@ExtendWith(MockitoExtension.class)
class SubscriptionFeatureServiceTest {
    @Mock SubscriptionRepository subscriptionRepository;
    @Mock PlanFeatureRepository planFeatureRepository;
    @Mock FeatureRepository featureRepository;
    @Mock PlanRepository planRepository;
    @Mock BranchRepository branchRepository;
    @Mock AuthorizationService authorization;
    @InjectMocks SubscriptionFeatureService service;
    UUID organizationId = UUID.randomUUID(), branchId = UUID.randomUUID(), planId = UUID.randomUUID(), featureId = UUID.randomUUID();
    Branch branch = new Branch();
    Plan plan = new Plan();
    Subscription subscription = new Subscription();

    @BeforeEach void setup() {
        Company company = new Company();
        ReflectionTestUtils.setField(company, "id", UUID.randomUUID());
        Organization org = new Organization();
        ReflectionTestUtils.setField(org, "id", organizationId);
        org.setCompany(company);
        branch.setOrganization(org);
        branch.setStatus("ACTIVE");
        plan.setCompany(company);
        plan.setStatus("ACTIVE");
        subscription.setPlanId(planId);
        subscription.setStatus("ACTIVE");
        subscription.setStartAt(Instant.now().minusSeconds(60));
        subscription.setCurrentPeriodEnd(Instant.now().plusSeconds(60));
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));
    }

    void currentSubscription() {
        when(subscriptionRepository.findFirstByOrganizationIdAndBranchIdAndStatusInOrderByStartAtDesc(eq(organizationId), eq(branchId), anyCollection()))
                .thenReturn(Optional.of(subscription));
    }

    void enabledFeature(boolean enabled) {
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        Feature feature = new Feature();
        ReflectionTestUtils.setField(feature, "id", featureId);
        feature.setStatus("ACTIVE");
        when(featureRepository.findByCode("LAB_ENABLED")).thenReturn(Optional.of(feature));
        PlanFeature binding = new PlanFeature();
        binding.setEnabled(enabled);
        when(planFeatureRepository.findByPlanIdAndFeatureId(planId, featureId)).thenReturn(Optional.of(binding));
    }

    @Test void enabledForCurrentMatchingBranchAndPlan() {
        currentSubscription(); enabledFeature(true);
        assertThat(service.isFeatureEnabled(organizationId, branchId, "LAB_ENABLED")).isTrue();
        verify(subscriptionRepository, never()).findFirstByOrganizationIdAndStatusIn(any(), anyCollection());
    }

    @Test void disabledPlanFeatureIsRejected() {
        currentSubscription(); enabledFeature(false);
        assertThatThrownBy(() -> service.requireFeature(organizationId, branchId, "LAB_ENABLED")).isInstanceOf(BusinessRuleException.class);
    }

    @Test void expiredPeriodIsDeniedEvenBeforeStatusWorkerRuns() {
        currentSubscription();
        subscription.setCurrentPeriodEnd(Instant.now().minusSeconds(1));
        assertThat(service.isFeatureEnabled(organizationId, branchId, "LAB_ENABLED")).isFalse();
        verifyNoInteractions(featureRepository, planRepository);
    }

    @Test void cannotBorrowSubscriptionFromAnotherBranch() {
        assertThat(service.isFeatureEnabled(organizationId, branchId, "LAB_ENABLED")).isFalse();
        verify(subscriptionRepository).findFirstByOrganizationIdAndBranchIdAndStatusInOrderByStartAtDesc(eq(organizationId), eq(branchId), anyCollection());
        verifyNoInteractions(featureRepository, planRepository);
    }

    @Test void rejectsBranchFromAnotherOrganization() {
        assertThat(service.isFeatureEnabled(UUID.randomUUID(), branchId, "LAB_ENABLED")).isFalse();
        verifyNoInteractions(subscriptionRepository);
    }

    @Test void rejectsInactivePlan() {
        currentSubscription();
        plan.setStatus("INACTIVE");
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        assertThat(service.isFeatureEnabled(organizationId, branchId, "LAB_ENABLED")).isFalse();
        verifyNoInteractions(featureRepository);
    }
}
