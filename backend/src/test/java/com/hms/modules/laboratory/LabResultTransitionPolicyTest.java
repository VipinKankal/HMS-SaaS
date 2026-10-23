package com.hms.modules.laboratory;

import com.hms.modules.laboratory.policy.LabResultTransitionPolicy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.InvalidStateTransitionException;
class LabResultTransitionPolicyTest {

    private final LabResultTransitionPolicy policy = new LabResultTransitionPolicy();

    @Test
    void allowsFollowingFlow() {
        assertThatCode(() -> policy.validate("RESULT_ENTERED", "VERIFIED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("VERIFIED", "FINALIZED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("VERIFIED", "RESULT_ENTERED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("FINALIZED", "AMENDED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("AMENDED", "RESULT_ENTERED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("AMENDED", "VERIFIED")).doesNotThrowAnyException();
    }

    @Test
    void rejectsInvalidTransitions() {
        assertThatThrownBy(() -> policy.validate("RESULT_ENTERED", "FINALIZED"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("FINALIZED", "RESULT_ENTERED"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("FINALIZED", null))
                .isInstanceOf(InvalidStateTransitionException.class);
    }
}