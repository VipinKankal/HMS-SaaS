package com.hms.modules.patientportal.dto.request;

import jakarta.validation.constraints.NotBlank;

public record PatientPortalLoginRequest(
        @NotBlank String identifier,
        @NotBlank String password
) {
}