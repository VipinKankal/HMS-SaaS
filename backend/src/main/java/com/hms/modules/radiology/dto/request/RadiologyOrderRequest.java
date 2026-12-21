package com.hms.modules.radiology.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.UUID;

public record RadiologyOrderRequest(
        @NotNull(message = "must not be null")
        UUID patientId,

        UUID opdVisitId,

        UUID admissionId,

        @NotNull(message = "must not be null")
        UUID procedureId,

        UUID orderedBy,

        @Size(max = 50, message = "must be at most 50 characters")
        String priority,

        @Size(max = 2000, message = "must be at most 2000 characters")
        String clinicalIndication,

        @NotNull(message = "must not be null")
        LocalDateTime displayedBookingAt
) { }