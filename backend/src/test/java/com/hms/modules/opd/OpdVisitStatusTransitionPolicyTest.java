package com.hms.modules.opd;

import com.hms.modules.opd.policy.OpdVisitStatusTransitionPolicy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.hms.common.exception.InvalidStateTransitionException;
class OpdVisitStatusTransitionPolicyTest {

    private final OpdVisitStatusTransitionPolicy policy = new OpdVisitStatusTransitionPolicy();

    @Test
    void registeredToInConsultation_allowed() {
        assertDoesNotThrow(() -> policy.validate("REGISTERED", "IN_CONSULTATION"));
    }

    @Test
    void completedToWaiting_notAllowed() {
        assertThrows(InvalidStateTransitionException.class, () -> policy.validate("COMPLETED", "WAITING"));
    }

    @Test
    void waitingToCancelled_allowed() {
        assertDoesNotThrow(() -> policy.validate("WAITING", "CANCELLED"));
    }
}