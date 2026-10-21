package com.hms.modules.opd.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record OpdVisitRequest(
        @NotNull UUID organizationId,
        @NotNull UUID branchId,
        @NotNull UUID patientId,
        UUID doctorId,
        UUID departmentId,
        UUID appointmentId,
        UUID visitTypeId,
        @Size(max = 40) String status,
        Instant checkInAt
) { }