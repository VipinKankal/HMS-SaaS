package com.hms.modules.radiology;

import com.hms.modules.radiology.policy.RadiologyOrderStatusTransitionPolicy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.InvalidStateTransitionException;
class RadiologyOrderStatusTransitionPolicyTest {

    private final RadiologyOrderStatusTransitionPolicy policy = new RadiologyOrderStatusTransitionPolicy();

    @Test
    void allowsFollowingFlow() {
        assertThatCode(() -> policy.validate("ORDERED", "SCHEDULED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("ORDERED", "CANCELLED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("SCHEDULED", "IN_PROGRESS")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("IN_PROGRESS", "COMPLETED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("COMPLETED", "REPORTED")).doesNotThrowAnyException();
    }

    @Test
    void rejectsInvalidTransitions() {
        assertThatThrownBy(() -> policy.validate("ORDERED", "REPORTED"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("COMPLETED", "IN_PROGRESS"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("REPORTED", "SCHEDULED"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("CANCELLED", "SCHEDULED"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("ORDERED", null))
                .isInstanceOf(InvalidStateTransitionException.class);
    }
}