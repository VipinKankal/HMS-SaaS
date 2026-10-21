package com.hms.modules.dicom.dto.response;

/**
 * Series-level metadata retrieved from the PACS.
 */
public record PacsSeriesMetadata(
        String seriesInstanceUid,
        String seriesNumber,
        String modality,
        String seriesDescription,
        String pacsSeriesId,
        Integer instanceCount) {
}
