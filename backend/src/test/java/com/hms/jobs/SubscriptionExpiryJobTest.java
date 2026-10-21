package com.hms.jobs;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.security.tenant.TenantContextHolder;
import com.hms.jobs.task.SubscriptionExpiryJob;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.repository.SubscriptionRepository;
@ExtendWith(MockitoExtension.class)
class SubscriptionExpiryJobTest {

    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private AuditService auditService;

    private SubscriptionExpiryJob job;

    @BeforeEach
    void setUp() {
        job = new SubscriptionExpiryJob(subscriptionRepository, auditService);
    }

    @Test
    void expiresDueActiveSubscriptionUnderItsTenantContext() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Subscription subscription = mock(Subscription.class);
        when(subscription.getOrganizationId()).thenReturn(organizationId);
        when(subscription.getBranchId()).thenReturn(branchId);
        when(subscriptionRepository.findByStatusInAndCurrentPeriodEndBefore(any(), any()))
                .thenReturn(List.of(subscription));

        job.expireDueSubscriptions();

        verify(subscription).setStatus("EXPIRED");
        verify(subscription).setExpiredAt(any());
        verify(subscriptionRepository).save(subscription);
        verify(auditService).record(any(AuditService.AuditEntry.class));
        assertThat(TenantContextHolder.current()).isEmpty();
    }

    @Test
    void leavesNonDueSubscriptionsUntouched() {
        when(subscriptionRepository.findByStatusInAndCurrentPeriodEndBefore(any(), any()))
                .thenReturn(List.of());

        job.expireDueSubscriptions();

        verify(subscriptionRepository, never()).save(any(Subscription.class));
        verify(auditService, never()).record(any(AuditService.AuditEntry.class));
    }
}