package com.hms.dicom;

import jakarta.validation.constraints.NotBlank;

/**
 * Request to fetch and persist a single DICOM instance from the PACS.
 */
public record PacsInstanceRequest(
        @NotBlank(message = "seriesInstanceUid is required") String seriesInstanceUid,
        @NotBlank(message = "sopInstanceUid is required") String sopInstanceUid) {
}
