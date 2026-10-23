package com.hms.modules.radiology.policy;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

import com.hms.common.exception.InvalidStateTransitionException;
@Component
public class RadiologyReportStatusTransitionPolicy {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "PRELIMINARY", Set.of("FINALIZED"),
            "FINALIZED", Set.of("AMENDED"),
            "AMENDED", Set.of("FINALIZED")
    );

    public void validate(String currentStatus, String requestedStatus) {
        if (currentStatus == null || requestedStatus == null) {
            throw new InvalidStateTransitionException("Invalid radiology report status transition");
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of()).contains(requestedStatus)) {
            throw new InvalidStateTransitionException("Invalid radiology report status transition");
        }
    }
}