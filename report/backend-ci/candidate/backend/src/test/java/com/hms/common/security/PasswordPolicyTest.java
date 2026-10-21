package com.hms.common.security;

import org.junit.jupiter.api.Test;

import com.hms.common.exception.BusinessValidationException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy(8, true, true, true);

    @Test
    void acceptsPasswordMeetingAllRules() {
        assertThatCode(() -> policy.validate("Str0ngPassw0rd")).doesNotThrowAnyException();
    }

    @Test
    void rejectsNullOrShortPassword() {
        assertThatThrownBy(() -> policy.validate(null)).isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(() -> policy.validate("Ab1")).isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void rejectsPasswordWithoutUppercase() {
        assertThatThrownBy(() -> policy.validate("lowercase123")).isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void rejectsPasswordWithoutLowercase() {
        assertThatThrownBy(() -> policy.validate("UPPERCASE123")).isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void rejectsPasswordWithoutDigit() {
        assertThatThrownBy(() -> policy.validate("NoDigitsHere")).isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void honoursCustomMinLength() {
        PasswordPolicy lenient = new PasswordPolicy(12, false, false, false);
        assertThatThrownBy(() -> lenient.validate("short")).isInstanceOf(BusinessValidationException.class);
        assertThatCode(() -> lenient.validate("longenoughpassword")).doesNotThrowAnyException();
    }
}
