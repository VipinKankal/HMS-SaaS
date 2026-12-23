package com.hms.modules.caretemplate.dto.response;

public record CareTemplateMedicineResponse(
        String medicineName,
        String dose,
        String frequency,
        Integer durationValue,
        String durationUnit,
        String foodTiming,
        Integer sortOrder) {
}
