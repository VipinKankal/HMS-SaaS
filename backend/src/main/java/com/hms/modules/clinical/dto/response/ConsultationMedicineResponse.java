package com.hms.modules.clinical.dto.response;

import java.math.BigDecimal;

public record ConsultationMedicineResponse(
        String name,
        String dose,
        String frequency,
        Integer duration,
        String durationUnit,
        String foodTiming,
        String notes,
        BigDecimal quantity
) { }
