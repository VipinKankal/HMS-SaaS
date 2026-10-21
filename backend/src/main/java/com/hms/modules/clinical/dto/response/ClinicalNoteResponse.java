package com.hms.modules.clinical.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ClinicalNoteResponse(
        UUID id,
        UUID patientId,
        UUID opdVisitId,
        UUID consultationId,
        UUID authorUserId,
        String noteType,
        String content,
        Integer versionNumber,
        String status,
        Instant finalizedAt,
        Instant createdAt,
        Instant updatedAt
) { }