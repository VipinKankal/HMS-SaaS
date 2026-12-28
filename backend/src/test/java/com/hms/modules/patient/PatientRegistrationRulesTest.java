package com.hms.modules.patient;

import com.hms.modules.patient.dto.request.PatientRegistrationRules;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PatientRegistrationRulesTest {

    @Test
    void validatesUnicodeNamesAndRejectsDigits() {
        assertThat(PatientRegistrationRules.isValidName("गजानन ओ'नील-Patel")).isTrue();
        assertThat(PatientRegistrationRules.isValidName("Asha2")).isFalse();
        assertThat(PatientRegistrationRules.isValidRegistrationName("", false)).isTrue();
        assertThat(PatientRegistrationRules.isValidRegistrationName("", true)).isFalse();
    }

    @Test
    void validatesIndianMobileNumbersAndPostalCodes() {
        assertThat(PatientRegistrationRules.isValidPhone("9876543210", "IN")).isTrue();
        assertThat(PatientRegistrationRules.isValidPhone("+91 98765 43210", "IN")).isTrue();
        assertThat(PatientRegistrationRules.isValidPhone("07700900100", "GB")).isFalse();
        assertThat(PatientRegistrationRules.isValidPostalCode("411001", "IN")).isTrue();
        assertThat(PatientRegistrationRules.isValidPostalCode("41100", "IN")).isFalse();
    }

    @Test
    void validatesIdentifierAgainstSelectedProofType() {
        assertThat(PatientRegistrationRules.isValidIdentifier("Other Government ID", "DEMO-REG-0001")).isTrue();
        assertThat(PatientRegistrationRules.isValidIdentifier("PAN Card", "ABCDE1234F")).isTrue();
        assertThat(PatientRegistrationRules.isValidIdentifier("PAN Card", "not-a-pan")).isFalse();
    }

    @Test
    void acceptsMononymWhileKeepingFirstNameRequired() {
        assertThat(PatientRegistrationRules.isValidRegistrationName("Cher", true)).isTrue();
        assertThat(PatientRegistrationRules.isValidRegistrationName("", false)).isTrue();
        assertThat(PatientRegistrationRules.isValidRegistrationName(null, true)).isFalse();
    }
}
