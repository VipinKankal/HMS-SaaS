package com.hms.modules.patientbilling;

import com.hms.modules.patientbilling.policy.PatientRefundStatusTransitionPolicy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.InvalidStateTransitionException;
class PatientRefundStatusTransitionPolicyTest {

    private final PatientRefundStatusTransitionPolicy policy = new PatientRefundStatusTransitionPolicy();

    @Test
    void requestedToApprovedIsAllowed() {
        assertThatCode(() -> policy.validate("REQUESTED", "APPROVED")).doesNotThrowAnyException();
    }

    @Test
    void approvedToProcessedIsAllowed() {
        assertThatCode(() -> policy.validate("APPROVED", "PROCESSED")).doesNotThrowAnyException();
    }

    @Test
    void requestedToProcessedIsRejected() {
        assertThatThrownBy(() -> policy.validate("REQUESTED", "PROCESSED"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void processedIsTerminal() {
        assertThatThrownBy(() -> policy.validate("PROCESSED", "APPROVED"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void nullStatusIsRejected() {
        assertThatThrownBy(() -> policy.validate(null, "APPROVED"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }
}