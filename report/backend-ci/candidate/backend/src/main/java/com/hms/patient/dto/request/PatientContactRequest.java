package com.hms.modules.patient.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PatientContactRequest(
        @NotBlank @Size(max = 50) String contactType,
        @NotBlank @Size(max = 255) String contactValue,
        Boolean isPrimary,
        Boolean verified
) { }
