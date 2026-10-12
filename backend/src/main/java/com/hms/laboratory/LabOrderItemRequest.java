package com.hms.laboratory;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record LabOrderItemRequest(
        @NotNull(message = "must not be null")
        UUID labTestMasterId,

        String priority
) { }