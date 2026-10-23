package com.hms.modules.radiology;

import com.hms.modules.radiology.policy.RadiologyReportStatusTransitionPolicy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.InvalidStateTransitionException;
class RadiologyReportStatusTransitionPolicyTest {

    private final RadiologyReportStatusTransitionPolicy policy = new RadiologyReportStatusTransitionPolicy();

    @Test
    void allowsFollowingFlow() {
        assertThatCode(() -> policy.validate("PRELIMINARY", "FINALIZED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("FINALIZED", "AMENDED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("AMENDED", "FINALIZED")).doesNotThrowAnyException();
    }

    @Test
    void rejectsInvalidTransitions() {
        assertThatThrownBy(() -> policy.validate("PRELIMINARY", "AMENDED"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("FINALIZED", "PRELIMINARY"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("FINALIZED", null))
                .isInstanceOf(InvalidStateTransitionException.class);
    }
}