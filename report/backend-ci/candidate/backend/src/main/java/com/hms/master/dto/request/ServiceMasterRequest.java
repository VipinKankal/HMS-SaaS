package com.hms.modules.master.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record ServiceMasterRequest(
        @NotBlank @Size(max = 100) String code,
        @NotBlank @Size(max = 250) String name,
        String description,
        @Size(max = 100) String serviceType,
        UUID departmentId,
        @PositiveOrZero BigDecimal defaultPrice,
        Boolean taxApplicable,
        @Size(max = 50) String taxCode,
        @Size(max = 30) String status
) { }
