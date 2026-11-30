package com.hms.modules.patient.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PatientIdentifierRequest(
        @NotBlank @Size(max = 100) String identifierType,
        @NotBlank @Size(max = 255) String identifierValue,
        @Size(max = 200) String issuingAuthority,
        Boolean isPrimary
) {
    @AssertTrue(message = "Identifier value is invalid for the selected proof type")
    public boolean isIdentifierValueValid() {
        return identifierType == null || identifierValue == null
                || PatientRegistrationRules.isValidIdentifier(identifierType, identifierValue);
    }
}
