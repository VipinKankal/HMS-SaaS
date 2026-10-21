package com.hms.modules.laboratory.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

public record LabResultRequest(
        @Size(max = 2000, message = "must be at most 2000 characters")
        String resultSummary,

        List<@Valid LabResultValueRequest> values
) { }