package com.hms.laboratory.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record LabOrderItemRequest(
        @NotNull(message = "must not be null")
        UUID labTestMasterId,

        String priority
) { }