package com.hms.modules.staff.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Weekly schedule for a branch. */
public record StaffWeekScheduleResponse(
        UUID branchId,
        LocalDate weekStart,
        LocalDate weekEnd,
        List<StaffShiftResponse> shifts
) { }
