package com.hms.modules.organization.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record HolidayRequest(
        @NotNull UUID organizationId,
        UUID branchId,
        @NotNull LocalDate holidayDate,
        @NotBlank @Size(max = 150) String name,
        String description,
        @Size(max = 30) String status
) { }
