package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Optional extension for legacy clients; the account-creation wizard supplies this in full. */
public record StaffProfessionalDetailsRequest(
        @Pattern(regexp = "FEMALE|MALE|OTHER|UNDISCLOSED") String gender,
        @Past LocalDate dateOfBirth,
        @Size(max = 1000) String residentialAddress,
        @NotBlank @Size(max = 300) String qualification,
        @Size(max = 100) String registrationNumber,
        @Size(max = 100) String medicalCouncil,
        @Size(max = 100) String registrationJurisdiction,
        @Size(max = 200) String specialization,
        @DecimalMin("0") @DecimalMax("80") BigDecimal experienceYears,
        @NotBlank @Size(max = 100) String designation,
        @NotBlank @Pattern(regexp = "FULL_TIME|PART_TIME|CONTRACT|VISITING") String employmentType,
        LocalDate joiningDate,
        @Size(max = 300) String languages,
        @Size(max = 100) String assignedDesk,
        @Size(max = 100) String laboratorySection,
        @Size(max = 300) String imagingExpertise,
        @Size(max = 100) String consultationModes,
        @Size(max = 100) String doctorLevel
) {
    @Override public String toString() { return "StaffProfessionalDetailsRequest[redacted]"; }
}
