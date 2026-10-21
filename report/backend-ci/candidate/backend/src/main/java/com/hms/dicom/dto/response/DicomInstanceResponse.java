package com.hms.modules.dicom.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DicomInstanceResponse(
        UUID id,
        String sopInstanceUid,
        String instanceNumber,
        String pacsInstanceId,
        String storageReference,
        String status,
        Instant createdAt,
        Instant updatedAt) {
}
