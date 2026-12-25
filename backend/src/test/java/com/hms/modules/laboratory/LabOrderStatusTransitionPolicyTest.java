package com.hms.modules.laboratory;

import com.hms.modules.laboratory.policy.LabOrderStatusTransitionPolicy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.InvalidStateTransitionException;
class LabOrderStatusTransitionPolicyTest {

    private final LabOrderStatusTransitionPolicy policy = new LabOrderStatusTransitionPolicy();

    @Test
    void allowsFollowingFlow() {
        assertThatCode(() -> policy.validate("ORDERED", "IN_PROGRESS")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("ORDERED", "REPORTED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("IN_PROGRESS", "REPORTED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("COMPLETED", "REPORTED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("ORDERED", "CANCELLED")).doesNotThrowAnyException();
    }

    @Test
    void rejectsInvalidTransitions() {
        assertThatThrownBy(() -> policy.validate("ORDERED", "ORDERED"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("REPORTED", "IN_PROGRESS"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("CANCELLED", "ORDERED"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("REPORTED", null))
                .isInstanceOf(InvalidStateTransitionException.class);
    }
}