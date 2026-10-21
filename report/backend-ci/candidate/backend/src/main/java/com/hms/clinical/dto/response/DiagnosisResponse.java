package com.hms.modules.clinical.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DiagnosisResponse(
        UUID id,
        UUID patientId,
        UUID opdVisitId,
        UUID diagnosisMasterId,
        String codeSnapshot,
        String nameSnapshot,
        String diagnosisType,
        String status,
        UUID diagnosedBy,
        Instant diagnosedAt,
        Instant resolvedAt,
        Instant createdAt,
        Instant updatedAt
) { }