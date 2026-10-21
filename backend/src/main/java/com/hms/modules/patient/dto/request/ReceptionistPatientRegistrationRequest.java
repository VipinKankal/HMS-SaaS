package com.hms.modules.patient.dto.request;

import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.UUID;

/** Full receptionist registration command. It is deliberately separate from generic patient updates. */
public record ReceptionistPatientRegistrationRequest(
        @NotBlank @Size(max = 100) String firstName,
        @Size(max = 100) String lastName,
        LocalDate dateOfBirth,
        @Min(0) @Max(130) Integer estimatedAgeYears,
        @NotNull UUID genderId,
        @Pattern(regexp = "|[0-9+() -]{7,30}") String mobileNumber,
        @Pattern(regexp = "|[0-9+() -]{7,30}") String alternateMobile,
        @Email @Size(max = 255) String emailAddress,
        @Size(max = 300) String addressLine,
        @Size(max = 120) String city,
        @Size(max = 120) String state,
        @Size(max = 20) String pinCode,
        @Size(max = 100) String identityDocumentType,
        @Size(max = 255) String identityDocumentReference,
        @Pattern(regexp = "|[0-9]{14}") String abhaNumber,
        @Size(max = 150) String emergencyContactName,
        @Pattern(regexp = "|[0-9+() -]{7,30}") String emergencyContactNumber,
        @Size(max = 50) String emergencyContactRelationship,
        @Size(max = 150) String guardianName,
        @NotBlank @Pattern(regexp = "ABHA|NON_ABHA") String registrationPath,
        UUID relatedPatientId,
        @Pattern(regexp = "|FATHER|MOTHER|SON|DAUGHTER|HUSBAND|WIFE|BROTHER|SISTER|GRANDFATHER|GRANDMOTHER|GRANDSON|GRANDDAUGHTER|GUARDIAN|OTHER") String relationshipType
) {
    @AssertTrue(message = "Provide either date of birth or estimated age")
    public boolean hasAgeInformation() { return dateOfBirth != null || estimatedAgeYears != null; }
    @AssertTrue(message = "ABHA number is required for the ABHA registration pathway")
    public boolean hasAbhaWhenRequired() { return !"ABHA".equals(registrationPath) || (abhaNumber != null && !abhaNumber.isBlank()); }
    @AssertTrue(message = "Choose both an existing patient and relationship, or neither")
    public boolean hasCompleteFamilyLink() { return (relatedPatientId == null) == (relationshipType == null || relationshipType.isBlank()); }
}
