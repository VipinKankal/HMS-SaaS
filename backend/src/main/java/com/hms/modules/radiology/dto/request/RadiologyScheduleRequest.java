package com.hms.modules.radiology.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record RadiologyScheduleRequest(
        @NotNull(message = "must not be null")
        UUID modalityId,

        UUID technicianUserId
) { }