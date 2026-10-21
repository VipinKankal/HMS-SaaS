package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record LabSampleRequest(
        UUID sampleTypeId,

        @Size(max = 100, message = "must be at most 100 characters")
        String barcode,

        Instant collectedAt,

        UUID collectedBy
) { }