package com.hms.jobs.task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import com.hms.modules.audit.service.AuditService;
import com.hms.security.tenant.TenantContextScope;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.repository.SubscriptionRepository;
/**
 * Durable subscription-expiry worker (§16, §17, §56). Any TRIAL/ACTIVE/PAUSED subscription whose
 * current period has ended is transitioned to EXPIRED. Each transition runs under the tenant
 * context persisted on the subscription and is audited.
 */
@Component
@ConditionalOnProperty(prefix = "hms.jobs.subscription-expiry", name = "enabled", havingValue = "true",
        matchIfMissing = true)
public class SubscriptionExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionExpiryJob.class);

    private static final Set<String> EXPIRABLE_STATUSES = Set.of("TRIAL", "ACTIVE", "PAUSED");
    private static final String STATUS_EXPIRED = "EXPIRED";

    private final SubscriptionRepository subscriptionRepository;
    private final AuditService auditService;

    public SubscriptionExpiryJob(SubscriptionRepository subscriptionRepository, AuditService auditService) {
        this.subscriptionRepository = subscriptionRepository;
        this.auditService = auditService;
    }

    @Transactional
    @Scheduled(fixedDelayString = "${hms.jobs.subscription-expiry.fixed-delay-ms:3600000}",
            initialDelayString = "${hms.jobs.subscription-expiry.initial-delay-ms:300000}")
    public void expireDueSubscriptions() {
        Instant now = Instant.now();
        List<Subscription> due = subscriptionRepository.findByStatusInAndCurrentPeriodEndBefore(
                EXPIRABLE_STATUSES, now);
        for (Subscription subscription : due) {
            TenantContextScope.run(subscription.getOrganizationId(), subscription.getBranchId(), null, () -> {
                subscription.setStatus(STATUS_EXPIRED);
                subscription.setExpiredAt(now);
                subscription.setUpdatedAt(now);
                subscriptionRepository.save(subscription);
                auditService.record(AuditService.AuditEntry.of(
                                "SUBSCRIPTION", "SUBSCRIPTION_EXPIRED", "Subscription", subscription.getId()));
            });
            log.info("Expired subscription {} for organization {}", subscription.getId(),
                    subscription.getOrganizationId());
        }
    }
}