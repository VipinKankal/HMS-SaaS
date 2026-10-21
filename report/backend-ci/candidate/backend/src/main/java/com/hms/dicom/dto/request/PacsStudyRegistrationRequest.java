package com.hms.modules.dicom.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Request to register a PACS study reference for an existing radiology study.
 */
public record PacsStudyRegistrationRequest(
        @NotNull(message = "radiologyStudyId is required") UUID radiologyStudyId,
        @Size(max = 200, message = "patientName must not exceed 200 characters") String patientName,
        @Size(max = 50, message = "modality must not exceed 50 characters") String modality,
        @Size(max = 500, message = "studyDescription must not exceed 500 characters") String studyDescription,
        LocalDate studyDate) {
}
