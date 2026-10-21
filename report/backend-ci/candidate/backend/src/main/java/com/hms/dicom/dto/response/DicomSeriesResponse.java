package com.hms.modules.dicom.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DicomSeriesResponse(
        UUID id,
        String seriesInstanceUid,
        String seriesNumber,
        String modality,
        String seriesDescription,
        String pacsSeriesId,
        String status,
        Instant createdAt,
        Instant updatedAt) {
}
