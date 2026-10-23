package com.hms.modules.opd.policy;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

import com.hms.common.exception.InvalidStateTransitionException;
@Component
public class OpdVisitStatusTransitionPolicy {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "REGISTERED", Set.of("WAITING", "IN_CONSULTATION", "COMPLETED", "CANCELLED"),
            "WAITING", Set.of("IN_CONSULTATION", "COMPLETED", "CANCELLED"),
            "IN_CONSULTATION", Set.of("COMPLETED", "CANCELLED"),
            "COMPLETED", Set.of(),
            "CANCELLED", Set.of()
    );

    public void validate(String currentStatus, String requestedStatus) {
        if (currentStatus == null || requestedStatus == null) {
            throw new InvalidStateTransitionException("Invalid OPD visit status transition");
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of()).contains(requestedStatus)) {
            throw new InvalidStateTransitionException("Invalid OPD visit status transition");
        }
    }
}