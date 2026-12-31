package com.hms.modules.caretemplate.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CareTemplateMedicineRequest(
        @NotBlank @Size(max = 160) String medicineName,
        @Size(max = 64) String dose,
        @Size(max = 64) String frequency,
        @Positive Integer durationValue,
        @Pattern(regexp = "DAYS|WEEKS|MONTHS") String durationUnit,
        @Pattern(regexp = "BEFORE_FOOD|AFTER_FOOD|WITH_FOOD|ANY_TIME|INDEPENDENT") String foodTiming,
        @NotNull @PositiveOrZero Integer sortOrder,
        @Positive         @Positive @Digits(integer = 9, fraction = 3) BigDecimal quantity) {
}
