package com.hms.modules.patientbilling.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public record PatientRefundExecutionRequest(
        @NotBlank
        @Pattern(regexp = "(?i)CASH|UPI|CARD|BANK_TRANSFER")
        String executionMethod,

        @NotNull
        @Digits(integer = 15, fraction = 4)
        BigDecimal executedAmount,

        @NotNull
        Instant executedAt,

        @Size(max = 255)
        String executionReference,

        @Size(max = 500)
        String executionNotes
) { }
