package com.hms.modules.clinical.dto.request;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PrescriptionItemRequest(
        @jakarta.validation.constraints.NotBlank @Size(max = 250) String medicineName,
        @Size(max = 100) String dosage,
        @Size(max = 100) String frequency,
        @Size(max = 100) String route,
        @PositiveOrZero Integer durationValue,
        @Size(max = 30) String durationUnit,
        @PositiveOrZero BigDecimal quantity,
        String instructions
) { }
