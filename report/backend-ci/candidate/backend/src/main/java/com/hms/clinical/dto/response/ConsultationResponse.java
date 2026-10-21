package com.hms.modules.clinical.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ConsultationResponse(
        UUID id,
        UUID opdVisitId,
        UUID doctorId,
        String chiefComplaint,
        String historyOfPresentIllness,
        String examinationNotes,
        String assessment,
        String plan,
        String status,
        Instant completedAt,
        Instant amendedAt,
        Instant createdAt,
        Instant updatedAt
) { }