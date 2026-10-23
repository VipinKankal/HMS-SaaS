package com.hms.modules.saasbilling.policy;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

import com.hms.common.exception.InvalidStateTransitionException;
/**
 * SaaS invoice lifecycle: DRAFT → ISSUED → (PARTIALLY_PAID) → PAID. CANCELLED is reachable before
 * payment completes. PAID and CANCELLED are terminal.
 */
@Component
public class SaasInvoiceStatusTransitionPolicy {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "DRAFT", Set.of("ISSUED", "CANCELLED"),
            "ISSUED", Set.of("PARTIALLY_PAID", "PAID", "CANCELLED"),
            "PARTIALLY_PAID", Set.of("PARTIALLY_PAID", "PAID", "CANCELLED"),
            "PAID", Set.of(),
            "CANCELLED", Set.of()
    );

    public void validate(String currentStatus, String requestedStatus) {
        if (currentStatus == null || requestedStatus == null) {
            throw new InvalidStateTransitionException("Invalid SaaS invoice status transition");
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of()).contains(requestedStatus)) {
            throw new InvalidStateTransitionException("Invalid SaaS invoice status transition");
        }
    }
}
