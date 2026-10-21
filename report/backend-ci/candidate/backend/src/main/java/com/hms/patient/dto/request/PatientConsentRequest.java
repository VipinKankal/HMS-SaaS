package com.hms.modules.patient.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record PatientConsentRequest(
        @NotBlank @Size(max = 100) String consentType,
        @Size(max = 50) String consentVersion,
        UUID evidenceDocumentId
) { }
