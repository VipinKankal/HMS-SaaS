package com.hms.modules.clinical.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Digits;
import java.math.BigDecimal;

public record ConsultationMedicineRequest(
        @NotBlank @Size(max = 250) String name,
        @NotBlank @Size(max = 100) String dose,
        @NotBlank @Size(max = 100) String frequency,
        @NotNull @Positive Integer duration,
        @NotBlank @Size(max = 30) String durationUnit,
        @NotBlank @Size(max = 100) String foodTiming,
        @Size(max = 2000) String notes,
        @Positive @Digits(integer = 9, fraction = 3) BigDecimal quantity
) { }
