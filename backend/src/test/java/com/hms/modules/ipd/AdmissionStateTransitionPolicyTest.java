package com.hms.modules.ipd;

import com.hms.modules.ipd.policy.AdmissionStateTransitionPolicy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.InvalidStateTransitionException;
class AdmissionStateTransitionPolicyTest {

    private final AdmissionStateTransitionPolicy policy = new AdmissionStateTransitionPolicy();

    @Test
    void allowsAdmittedToDischarged() {
        assertThatCode(() -> policy.validate("ADMITTED", "DISCHARGED")).doesNotThrowAnyException();
    }

    @Test
    void allowsOnHoldRoundTrip() {
        assertThatCode(() -> policy.validate("ADMITTED", "ON_HOLD")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("ON_HOLD", "ADMITTED")).doesNotThrowAnyException();
    }

    @Test
    void rejectsTransitionFromTerminalState() {
        assertThatThrownBy(() -> policy.validate("DISCHARGED", "ADMITTED"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void rejectsUnknownTarget() {
        assertThatThrownBy(() -> policy.validate("ADMITTED", "UNKNOWN"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }
}
