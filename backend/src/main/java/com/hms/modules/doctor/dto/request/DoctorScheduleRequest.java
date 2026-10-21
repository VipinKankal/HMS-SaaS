package com.hms.modules.doctor.dto.request;

import java.util.UUID;

public record DoctorScheduleRequest(
        @jakarta.validation.constraints.NotNull UUID branchId,
        @jakarta.validation.constraints.NotNull UUID departmentId,
        @jakarta.validation.constraints.NotNull Short dayOfWeek,
        @jakarta.validation.constraints.NotNull java.time.LocalTime startTime,
        @jakarta.validation.constraints.NotNull java.time.LocalTime endTime,
        Integer slotDurationMinutes,
        @jakarta.validation.constraints.NotNull java.time.LocalDate effectiveFrom,
        java.time.LocalDate effectiveTo,
        @jakarta.validation.constraints.Size(max = 30) String status
) {
}
