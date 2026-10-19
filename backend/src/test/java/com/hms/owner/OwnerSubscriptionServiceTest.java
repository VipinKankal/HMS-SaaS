package com.hms.owner;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.security.AuthorizationService;
import com.hms.owner.service.OwnerSubscriptionService;
import com.hms.subscription.entity.Plan;
import com.hms.subscription.entity.Subscription;
import com.hms.subscription.repository.PlanRepository;
import com.hms.subscription.repository.SubscriptionRepository;

@ExtendWith(MockitoExtension.class)
class OwnerSubscriptionServiceTest {

    @Mock private AuthorizationService authorization;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private PlanRepository planRepository;
    @Mock private AuditService auditService;

    private OwnerSubscriptionService service;

    private final UUID organizationId = UUID.randomUUID();
    private final UUID subscriptionId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new OwnerSubscriptionService(authorization, subscriptionRepository,
                planRepository, auditService);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
    }

    private Subscription activeSubscription() {
        Subscription subscription = new Subscription();
        subscription.setId(subscriptionId);
        subscription.setOrganizationId(organizationId);
        subscription.setPlanId(UUID.randomUUID());
        subscription.setStatus("ACTIVE");
        subscription.setCurrentPeriodStart(Instant.now().minus(25, ChronoUnit.DAYS));
        subscription.setCurrentPeriodEnd(Instant.now().plus(5, ChronoUnit.DAYS));
        subscription.setPriceSnapshot(new BigDecimal("4999.0000"));
        subscription.setCurrencyCode("INR");
        return subscription;
    }

    private Plan monthlyPlan() {
        Plan plan = mock(Plan.class);
        when(plan.getBillingCycle()).thenReturn("MONTHLY");
        when(plan.getName()).thenReturn("Growth");
        return plan;
    }

    @Test
    void renewRejectsUnconfirmedPaymentWithoutExtendingLiveEntitlement() {
        Subscription subscription = activeSubscription();
        Instant previousEnd = subscription.getCurrentPeriodEnd();
        Instant previousStart = subscription.getCurrentPeriodStart();
        when(subscriptionRepository.findById(subscriptionId))
                .thenReturn(Optional.of(subscription));
        assertThatThrownBy(() -> service.renew(subscriptionId))
                .isInstanceOf(BusinessValidationException.class)
                .hasFieldOrPropertyWithValue("code", "PAYMENT_CONFIRMATION_REQUIRED");
        verify(subscriptionRepository, never()).save(subscription);
        verify(auditService, never()).record(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void renewRejectsUnconfirmedPaymentForLapsedSubscription() {
        Subscription subscription = activeSubscription();
        subscription.setCurrentPeriodEnd(Instant.now().minus(3, ChronoUnit.DAYS));
        subscription.setStatus("EXPIRED");
        when(subscriptionRepository.findById(subscriptionId))
                .thenReturn(Optional.of(subscription));
        assertThatThrownBy(() -> service.renew(subscriptionId))
                .isInstanceOf(BusinessValidationException.class)
                .hasFieldOrPropertyWithValue("code", "PAYMENT_CONFIRMATION_REQUIRED");
        verify(subscriptionRepository, never()).save(subscription);
    }

    @Test
    void renewRejectsCancelledSubscription() {
        Subscription subscription = activeSubscription();
        subscription.setStatus("CANCELLED");
        when(subscriptionRepository.findById(subscriptionId))
                .thenReturn(Optional.of(subscription));

        assertThatThrownBy(() -> service.renew(subscriptionId))
                .isInstanceOf(BusinessValidationException.class)
                .hasFieldOrPropertyWithValue("code", "SUBSCRIPTION_NOT_RENEWABLE");
    }

    @Test
    void renewRejectsSubscriptionFromAnotherOrganization() {
        Subscription subscription = activeSubscription();
        subscription.setOrganizationId(UUID.randomUUID());
        when(subscriptionRepository.findById(subscriptionId))
                .thenReturn(Optional.of(subscription));

        assertThatThrownBy(() -> service.renew(subscriptionId))
                .isInstanceOf(AuthorizationException.class);
    }
}
