package com.hms.modules.receptionist;

import com.hms.common.exception.InvalidStateTransitionException;

import java.util.Map;
import java.util.Set;

public class AdmissionRequestStateTransitionPolicy {

    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            "DRAFT", Set.of("PENDING_APPROVAL", "CANCELLED"),
            "PENDING_APPROVAL", Set.of("APPROVED", "REJECTED", "CANCELLED"),
            "APPROVED", Set.of("BED_ASSIGNED", "CANCELLED"),
            "BED_ASSIGNED", Set.of("ADMITTED", "CANCELLED"),
            "ADMITTED", Set.of(),
            "REJECTED", Set.of(),
            "CANCELLED", Set.of()
    );

    public void validate(String currentStatus, String requestedStatus) {
        if (currentStatus == null || requestedStatus == null) {
            throw new InvalidStateTransitionException(
                    "Status transition from " + currentStatus + " to " + requestedStatus + " is not allowed");
        }
        Set<String> allowed = TRANSITIONS.get(currentStatus);
        if (allowed == null || !allowed.contains(requestedStatus)) {
            throw new InvalidStateTransitionException(
                    "Status transition from " + currentStatus + " to " + requestedStatus + " is not allowed");
        }
    }

    public boolean canTransition(String currentStatus, String requestedStatus) {
        if (currentStatus == null || requestedStatus == null) {
            return false;
        }
        Set<String> allowed = TRANSITIONS.get(currentStatus);
        return allowed != null && allowed.contains(requestedStatus);
    }
}
