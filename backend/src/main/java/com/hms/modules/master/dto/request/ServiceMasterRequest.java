package com.hms.modules.master.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record ServiceMasterRequest(
        @Size(max = 100) String code,
        @NotBlank @Size(max = 250) String name,
        String description,
        @Size(max = 100) String serviceType,
        @Size(max = 30) String serviceCategory,
        UUID departmentId,
        @PositiveOrZero BigDecimal defaultPrice,
        Boolean taxApplicable,
        @Size(max = 50) String taxCode,
        @Size(max = 30) String status
) {
    public ServiceMasterRequest(String code, String name, String description, String serviceType,
                                UUID departmentId, BigDecimal defaultPrice, Boolean taxApplicable,
                                String taxCode, String status) {
        this(code, name, description, serviceType, null, departmentId, defaultPrice, taxApplicable, taxCode, status);
    }
}
