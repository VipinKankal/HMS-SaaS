package com.hms.modules.staff.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A staff duty assignment. */
public record StaffShiftResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID userId,
        String staffName,
        UUID shiftDefinitionId,
        String shiftCode,
        String shiftName,
        LocalDate shiftDate,
        Instant startAt,
        Instant endAt,
        String status,
        String notes,
        Instant createdAt,
        Instant updatedAt
) { }
