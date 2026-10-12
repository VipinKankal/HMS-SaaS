package com.hms.patientportal;

import jakarta.validation.constraints.NotBlank;

public record PatientPortalLoginRequest(
        @NotBlank String identifier,
        @NotBlank String password
) {
}