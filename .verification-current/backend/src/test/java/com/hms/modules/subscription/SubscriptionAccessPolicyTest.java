package com.hms.modules.subscription;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.assertj.core.api.Assertions.assertThat;

import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.security.SubscriptionAccessPolicy;
class SubscriptionAccessPolicyTest {
    private final Instant now = Instant.parse("2026-10-11T00:00:00Z");

    @Test void rejectsFutureAndExpiredPeriodsWithoutWaitingForWorker() {
        Subscription subscription = new Subscription();
        subscription.setStatus("ACTIVE");
        subscription.setStartAt(now.minusSeconds(60));
        subscription.setCurrentPeriodEnd(now.plusSeconds(60));
        assertThat(SubscriptionAccessPolicy.isCurrent(subscription, now)).isTrue();
        subscription.setStartAt(now.plusSeconds(1));
        assertThat(SubscriptionAccessPolicy.isCurrent(subscription, now)).isFalse();
        subscription.setStartAt(now.minusSeconds(60));
        subscription.setCurrentPeriodEnd(now);
        assertThat(SubscriptionAccessPolicy.isCurrent(subscription, now)).isFalse();
        subscription.setCurrentPeriodEnd(null);
        assertThat(SubscriptionAccessPolicy.isCurrent(subscription, now)).isFalse();
    }

    @Test void trialUsesTrialEndAndPausedOrTerminalStatesNeverGrantAccess() {
        Subscription subscription = new Subscription();
        subscription.setStartAt(now.minusSeconds(60));
        subscription.setTrialEndAt(now.plusSeconds(60));
        subscription.setCurrentPeriodEnd(now.plusSeconds(600));
        subscription.setStatus("TRIAL");
        assertThat(SubscriptionAccessPolicy.isCurrent(subscription, now)).isTrue();
        subscription.setTrialEndAt(now);
        assertThat(SubscriptionAccessPolicy.isCurrent(subscription, now)).isFalse();
        for (String state : new String[]{"PAUSED", "EXPIRED", "CANCELLED", "UNKNOWN"}) {
            subscription.setStatus(state);
            assertThat(SubscriptionAccessPolicy.isCurrent(subscription, now)).isFalse();
        }
    }
}
