package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record LabPackagePriceRequest(
        UUID packageId,
        Integer compositionVersion,
        UUID branchId,
        java.math.BigDecimal packagePrice,
        java.math.BigDecimal mrp,
        java.math.BigDecimal hospitalSellingPrice,
        java.time.Instant effectiveFrom,
        String reason
) { }
