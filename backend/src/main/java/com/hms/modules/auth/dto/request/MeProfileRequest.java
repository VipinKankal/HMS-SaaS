package com.hms.modules.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record MeProfileRequest(
        @NotBlank @Size(max = 300) String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 30) String mobile,
        @Pattern(regexp = "FEMALE|MALE|NON_BINARY|UNDISCLOSED") String gender,
        @Past LocalDate dateOfBirth,
        @Size(max = 30) String alternateMobile,
        @Email @Size(max = 255) String alternateEmail,
        @Size(max = 1000) String residentialAddress,
        @Size(max = 500) String emergencyContact,
        @Size(max = 100) String designation,
        @Pattern(regexp = "FULL_TIME|PART_TIME|CONTRACT|VISITING") String employmentType,
        LocalDate joiningDate,
        @Size(max = 50) String preferredLanguage,
        @Size(max = 100) String timeZone,
        @Size(max = 30) String dateFormat
) { }
