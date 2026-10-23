package com.hms.modules.radiology;

import com.hms.modules.radiology.policy.RadiologyStudyStatusTransitionPolicy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.InvalidStateTransitionException;
class RadiologyStudyStatusTransitionPolicyTest {

    private final RadiologyStudyStatusTransitionPolicy policy = new RadiologyStudyStatusTransitionPolicy();

    @Test
    void allowsFollowingFlow() {
        assertThatCode(() -> policy.validate("SCHEDULED", "IN_PROGRESS")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("IN_PROGRESS", "COMPLETED")).doesNotThrowAnyException();
    }

    @Test
    void rejectsInvalidTransitions() {
        assertThatThrownBy(() -> policy.validate("SCHEDULED", "COMPLETED"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("IN_PROGRESS", "IN_PROGRESS"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("COMPLETED", "IN_PROGRESS"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("SCHEDULED", null))
                .isInstanceOf(InvalidStateTransitionException.class);
    }
}