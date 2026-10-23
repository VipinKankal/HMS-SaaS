package com.hms.modules.ipd.policy;


import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

import com.hms.common.exception.InvalidStateTransitionException;
@Service
public class AdmissionStateTransitionPolicy {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "ADMITTED", Set.of("ON_HOLD", "DISCHARGED", "CANCELLED"),
            "ON_HOLD", Set.of("ADMITTED", "DISCHARGED", "CANCELLED"),
            "DISCHARGED", Set.of(),
            "CANCELLED", Set.of()
    );

    public void validate(String currentStatus, String requestedStatus) {
        if (currentStatus == null || requestedStatus == null
                || !ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of()).contains(requestedStatus)) {
            throw new InvalidStateTransitionException("Admission status transition is not allowed");
        }
    }
}
