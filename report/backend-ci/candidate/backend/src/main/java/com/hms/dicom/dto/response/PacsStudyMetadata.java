package com.hms.modules.dicom.dto.response;

import java.time.LocalDate;

/**
 * Study-level metadata retrieved from the PACS.
 */
public record PacsStudyMetadata(
        String studyInstanceUid,
        String accessionNumber,
        LocalDate studyDate,
        String studyDescription,
        String pacsStudyId,
        Integer seriesCount) {
}
