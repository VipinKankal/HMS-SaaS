package com.hms.modules.laboratory.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record LabOrderRequest(
        @NotNull(message = "must not be null")
        UUID patientId,

        UUID opdVisitId,

        UUID admissionId,

        UUID orderedBy,

        @Size(max = 30, message = "must be at most 30 characters")
        String priority,

        @Size(max = 2000, message = "must be at most 2000 characters")
        String clinicalNotes,

        @NotEmpty(message = "must not be empty")
        List<@Valid LabOrderItemRequest> items,

        @NotNull(message = "must not be null")
        LocalDateTime displayedBookingAt
) { }