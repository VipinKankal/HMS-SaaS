package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/** Assign a staff member to a configured shift on a date. */
public record StaffShiftAssignRequest(
        @NotNull UUID userId,
        @NotNull UUID shiftDefinitionId,
        @NotNull LocalDate shiftDate,
        @Size(max = 1000) String notes
) { }
