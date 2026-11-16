package com.hms.modules.subscription.policy;


import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

import com.hms.common.exception.InvalidStateTransitionException;
@Service
public class SubscriptionStateTransitionPolicy {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "PENDING", Set.of("ACTIVE", "CANCELLED"),
            "TRIAL", Set.of("ACTIVE"),
            "ACTIVE", Set.of("PAUSED", "EXPIRED", "CANCELLED"),
            "PAUSED", Set.of("ACTIVE", "EXPIRED", "CANCELLED"),
            "EXPIRED", Set.of("ACTIVE"),
            "CANCELLED", Set.of()
    );

    public void validate(String currentStatus, String requestedStatus) {
        if (currentStatus == null || requestedStatus == null
                || !ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of()).contains(requestedStatus)) {
            throw new InvalidStateTransitionException("Subscription status transition is not allowed");
        }
    }
}
