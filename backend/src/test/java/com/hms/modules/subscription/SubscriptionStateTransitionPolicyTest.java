package com.hms.modules.subscription;

import com.hms.modules.subscription.policy.SubscriptionStateTransitionPolicy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.InvalidStateTransitionException;
class SubscriptionStateTransitionPolicyTest {

    private final SubscriptionStateTransitionPolicy policy = new SubscriptionStateTransitionPolicy();

    @Test
    void allowsEverySpecifiedTransition() {
        assertThatCode(() -> policy.validate("TRIAL", "ACTIVE")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("ACTIVE", "PAUSED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("ACTIVE", "EXPIRED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("ACTIVE", "CANCELLED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("PAUSED", "ACTIVE")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("PAUSED", "EXPIRED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("PAUSED", "CANCELLED")).doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("EXPIRED", "ACTIVE")).doesNotThrowAnyException();
    }

    @Test
    void rejectsUnspecifiedTransitionsAndCancelledStateReactivation() {
        assertThatThrownBy(() -> policy.validate("TRIAL", "PAUSED"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("EXPIRED", "PAUSED"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("CANCELLED", "ACTIVE"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate("ACTIVE", "UNKNOWN"))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> policy.validate(null, "ACTIVE"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }
}
