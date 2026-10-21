package com.hms.modules.organization.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record HolidayResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        LocalDate holidayDate,
        String name,
        String description,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
