package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/** Update an existing duty assignment. */
public record StaffShiftUpdateRequest(
        @NotNull UUID shiftDefinitionId,
        @NotNull LocalDate shiftDate,
        @Size(max = 1000) String notes
) { }
