package com.hms.laboratory;

import com.hms.common.exception.InvalidStateTransitionException;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class LabResultTransitionPolicy {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "RESULT_ENTERED", Set.of("VERIFIED"),
            "VERIFIED", Set.of("FINALIZED", "RESULT_ENTERED"),
            "FINALIZED", Set.of("AMENDED"),
            "AMENDED", Set.of("RESULT_ENTERED", "VERIFIED")
    );

    public void validate(String currentStatus, String requestedStatus) {
        if (currentStatus == null || requestedStatus == null) {
            throw new InvalidStateTransitionException("Invalid lab result status transition");
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of()).contains(requestedStatus)) {
            throw new InvalidStateTransitionException("Invalid lab result status transition");
        }
    }
}