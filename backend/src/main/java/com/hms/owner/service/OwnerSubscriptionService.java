package com.hms.owner.service;

import com.hms.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.security.AuthorizationService;
import com.hms.owner.dto.response.OwnerSubscriptionRenewResponse;
import com.hms.subscription.entity.Plan;
import com.hms.subscription.entity.Subscription;
import com.hms.subscription.repository.PlanRepository;
import com.hms.subscription.repository.SubscriptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAmount;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Hospital Owner subscription renewal (FLOW-03 Page 05). Renewal extends the
 * current billing period only after an authoritative payment confirmation.
 * Owner-facing renewal initiation has not yet been wired to a provider-backed
 * payment attempt, so this service must never extend an entitlement directly.
 */
@Service
public class OwnerSubscriptionService {

    private static final Set<String> RENEWABLE_STATUSES = Set.of("ACTIVE", "TRIAL", "EXPIRED", "PAUSED");

    private final AuthorizationService authorization;
    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;
    private final AuditService auditService;

    public OwnerSubscriptionService(AuthorizationService authorization,
                                    SubscriptionRepository subscriptionRepository,
                                    PlanRepository planRepository,
                                    AuditService auditService) {
        this.authorization = authorization;
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.auditService = auditService;
    }

    @Transactional
    public OwnerSubscriptionRenewResponse renew(UUID subscriptionId) {
        authorization.requireRole("HOSPITAL_OWNER");
        UUID organizationId = authorization.requireOrganizationId();

        Subscription subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("SUBSCRIPTION_NOT_FOUND",
                        "Subscription not found"));
        if (!organizationId.equals(subscription.getOrganizationId())) {
            throw new AuthorizationException("ORGANIZATION_ACCESS_DENIED",
                    "Subscription belongs to a different organization");
        }
        if (!RENEWABLE_STATUSES.contains(subscription.getStatus())) {
            throw new BusinessValidationException("SUBSCRIPTION_NOT_RENEWABLE",
                    "Only ACTIVE, TRIAL, EXPIRED, or PAUSED subscriptions can be renewed");
        }

        // A request from an authenticated owner is not payment confirmation.
        // Renewal activation belongs to the verified SaaS payment webhook flow;
        // until an owner renewal creates a pending provider transaction, fail
        // closed instead of extending paid access for free.
        throw new BusinessValidationException("PAYMENT_CONFIRMATION_REQUIRED",
                "Subscription renewal requires a verified payment confirmation");

        /*
         * Retained below as the future post-confirmation transition logic. It
         * must be invoked only by a verified, idempotent payment event linked
         * to an issued renewal invoice, never by this HTTP owner action.
         */
        /*

        Plan plan = planRepository.findById(subscription.getPlanId())
                .orElseThrow(() -> new ResourceNotFoundException("PLAN_NOT_FOUND", "Plan not found"));

        Instant now = Instant.now();
        boolean live = subscription.getCurrentPeriodEnd() != null
                && subscription.getCurrentPeriodEnd().isAfter(now);
        String previousStatus = subscription.getStatus();
        Instant previousStart = subscription.getCurrentPeriodStart();
        Instant previousEnd = subscription.getCurrentPeriodEnd();

        TemporalAmount cycle = cycleOf(plan.getBillingCycle());
        Instant newStart = live && previousStart != null ? previousStart : now;
        Instant newEnd = (live ? previousEnd : now).atZone(ZoneOffset.UTC).plus(cycle).toInstant();

        subscription.setCurrentPeriodStart(newStart);
        subscription.setCurrentPeriodEnd(newEnd);
        subscription.setStatus("ACTIVE");
        subscription.setExpiredAt(null);
        subscription.setUpdatedAt(now);
        subscriptionRepository.save(subscription);

        auditService.record(AuditService.AuditEntry
                .of("SUBSCRIPTION", "RENEW_SUBSCRIPTION", "Subscription", subscription.getId())
                .withOrganization(organizationId)
                .withSnapshot(
                        Map.of("status", String.valueOf(previousStatus),
                                "previousPeriodEnd", String.valueOf(previousEnd)),
                        Map.of("currentPeriodStart", String.valueOf(newStart),
                                "currentPeriodEnd", String.valueOf(newEnd),
                                "billingCycle", String.valueOf(plan.getBillingCycle()))));

        return new OwnerSubscriptionRenewResponse(
                subscription.getId(),
                subscription.getBranchId(),
                plan.getName(),
                subscription.getStatus(),
                plan.getBillingCycle(),
                subscription.getCurrentPeriodStart(),
                subscription.getCurrentPeriodEnd(),
                subscription.getPriceSnapshot(),
                subscription.getCurrencyCode(),
                now);
        */
    }

    private static TemporalAmount cycleOf(String billingCycle) {
        String cycle = billingCycle == null ? "" : billingCycle.trim().toUpperCase(java.util.Locale.ROOT);
        return switch (cycle) {
            case "WEEKLY" -> Period.ofWeeks(1);
            case "DAILY", "DAY" -> Period.ofDays(1);
            case "QUARTERLY" -> Period.ofMonths(3);
            case "HALF_YEARLY", "SEMI_ANNUAL", "SEMIANNUAL" -> Period.ofMonths(6);
            case "ANNUAL", "YEARLY", "YEAR" -> Period.ofYears(1);
            default -> Period.ofMonths(1);
        };
    }
}
