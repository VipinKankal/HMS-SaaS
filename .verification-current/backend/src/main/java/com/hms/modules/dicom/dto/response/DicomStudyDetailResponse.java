package com.hms.modules.dicom.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DicomStudyDetailResponse(
        UUID id,
        UUID radiologyStudyId,
        String studyInstanceUid,
        String accessionNumber,
        UUID patientId,
        String pacsSystem,
        String pacsStudyId,
        LocalDate studyDate,
        String studyDescription,
        String status,
        List<DicomSeriesResponse> series,
        Instant createdAt,
        Instant updatedAt) {
}
