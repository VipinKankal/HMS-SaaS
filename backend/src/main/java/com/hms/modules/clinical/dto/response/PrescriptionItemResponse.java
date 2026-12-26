package com.hms.modules.clinical.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PrescriptionItemResponse(
        UUID id,
        UUID prescriptionId,
        String medicineName,
        String dosage,
        String frequency,
        String route,
        Integer durationValue,
        String durationUnit,
        BigDecimal quantity,
        String instructions,
        Instant createdAt,
        Instant updatedAt,
        String foodTiming
) { }