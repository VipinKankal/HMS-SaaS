package com.hms.modules.patient.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

public record PatientContactRequest(
        @NotBlank @Size(max = 50) String contactType,
        @NotBlank @Size(max = 255) String contactValue,
        Boolean isPrimary,
        Boolean verified,
        @Size(max = 5) String countryCode,
        @Size(max = 20) String postalCode
) {
    public PatientContactRequest(String contactType, String contactValue, Boolean isPrimary, Boolean verified) {
        this(contactType, contactValue, isPrimary, verified, null, null);
    }

    @AssertTrue(message = "Contact details are invalid for the selected type or country")
    public boolean isRegistrationContactValid() {
        if (contactType == null || contactValue == null) {
            return true;
        }
        return switch (contactType.toUpperCase(java.util.Locale.ROOT)) {
            case "MOBILE" ->
                    PatientRegistrationRules.isValidPhone(contactValue, countryCode);
            case "EMERGENCY_CONTACT_PHONE" ->
                    PatientRegistrationRules.isValidContactPhone(contactValue, countryCode);
            case "EMERGENCY_CONTACT_NAME" -> PatientRegistrationRules.isValidName(contactValue);
            case "EMERGENCY_CONTACT_RELATIONSHIP" ->
                    java.util.Set.of("Spouse", "Parent", "Child", "Sibling", "Friend", "Other")
                            .contains(contactValue);
            case "ADDRESS" -> PatientRegistrationRules.isValidPostalCode(postalCode, countryCode);
            default -> true;
        };
    }
}
