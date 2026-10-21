package com.hms.modules.subscription.security;

import java.time.Instant;

import com.hms.modules.subscription.entity.Subscription;
/** Entitlement dates are enforced even when an expiry worker has not run yet. */
public final class SubscriptionAccessPolicy {
    private SubscriptionAccessPolicy() { }

    public static boolean isCurrent(Subscription subscription, Instant now) {
        if (subscription.getStartAt() == null || subscription.getStartAt().isAfter(now)) return false;
        Instant end;
        if ("TRIAL".equals(subscription.getStatus())) end = subscription.getTrialEndAt();
        else if ("ACTIVE".equals(subscription.getStatus())) end = subscription.getCurrentPeriodEnd();
        else return false;
        return end != null && end.isAfter(now)
                && (subscription.getCurrentPeriodStart() == null || !subscription.getCurrentPeriodStart().isAfter(now));
    }
}
