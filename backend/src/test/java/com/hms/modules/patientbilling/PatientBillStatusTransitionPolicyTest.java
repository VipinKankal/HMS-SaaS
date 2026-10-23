package com.hms.modules.patientbilling;

import com.hms.modules.patientbilling.policy.PatientBillStatusTransitionPolicy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.InvalidStateTransitionException;
class PatientBillStatusTransitionPolicyTest {

    private final PatientBillStatusTransitionPolicy policy = new PatientBillStatusTransitionPolicy();

    @Test
    void draftToIssuedIsAllowed() {
        assertThatCode(() -> policy.validate("DRAFT", "ISSUED")).doesNotThrowAnyException();
    }

    @Test
    void draftToCancelledIsAllowed() {
        assertThatCode(() -> policy.validate("DRAFT", "CANCELLED")).doesNotThrowAnyException();
    }

    @Test
    void issuedToIssuedIsRejected() {
        assertThatThrownBy(() -> policy.validate("ISSUED", "ISSUED"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void issueCannotMoveBackToDraft() {
        assertThatThrownBy(() -> policy.validate("ISSUED", "DRAFT"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void nullStatusIsRejected() {
        assertThatThrownBy(() -> policy.validate(null, "ISSUED"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }
}