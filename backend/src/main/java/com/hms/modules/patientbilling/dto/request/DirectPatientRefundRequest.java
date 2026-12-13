package com.hms.modules.patientbilling.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record DirectPatientRefundRequest(
        @NotNull UUID patientPaymentId,
        @NotNull UUID refundMethodId,
        @NotNull @DecimalMin("0.0001") BigDecimal amount,
        @Size(max = 500) String reason,
        @NotBlank @Pattern(regexp = "(?i)CASH|UPI|CARD|BANK_TRANSFER") String executionMethod,
        @Size(max = 255) String executionReference,
        @Size(max = 500) String executionNotes
) { }
