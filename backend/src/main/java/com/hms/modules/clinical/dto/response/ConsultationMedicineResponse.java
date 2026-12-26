package com.hms.modules.clinical.dto.response;

public record ConsultationMedicineResponse(
        String name,
        String dose,
        String frequency,
        Integer duration,
        String durationUnit,
        String foodTiming,
        String notes
) { }
