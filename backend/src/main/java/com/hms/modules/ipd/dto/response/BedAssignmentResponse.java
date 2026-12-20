package com.hms.modules.ipd.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record BedAssignmentResponse(
        UUID id,
        UUID admissionId,
        UUID bedId,
        Instant assignedAt,
        Instant releasedAt,
        String status,
        UUID assignedBy,
        String releaseReason,
        Instant createdAt,
        Instant updatedAt,
        BigDecimal ipdDailyTariff,
        String ipdCurrencyCode
) { }
