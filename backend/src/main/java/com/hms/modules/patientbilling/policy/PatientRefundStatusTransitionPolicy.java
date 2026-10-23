package com.hms.modules.patientbilling.policy;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

import com.hms.common.exception.InvalidStateTransitionException;
@Component
public class PatientRefundStatusTransitionPolicy {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "REQUESTED", Set.of("APPROVED"),
            "APPROVED", Set.of("PROCESSED"),
            "PROCESSED", Set.of()
    );

    public void validate(String currentStatus, String requestedStatus) {
        if (currentStatus == null || requestedStatus == null) {
            throw new InvalidStateTransitionException("Invalid patient refund status transition");
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of()).contains(requestedStatus)) {
            throw new InvalidStateTransitionException("Invalid patient refund status transition");
        }
    }
}