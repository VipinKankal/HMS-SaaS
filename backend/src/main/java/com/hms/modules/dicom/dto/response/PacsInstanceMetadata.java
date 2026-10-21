package com.hms.modules.dicom.dto.response;

/**
 * Instance-level (SOP) metadata retrieved from the PACS.
 */
public record PacsInstanceMetadata(
        String sopInstanceUid,
        String instanceNumber,
        String pacsInstanceId,
        String seriesInstanceUid,
        String storageReference) {
}
