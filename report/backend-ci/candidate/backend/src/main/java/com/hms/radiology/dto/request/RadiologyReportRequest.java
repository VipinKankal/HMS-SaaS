package com.hms.modules.radiology.dto.request;

import jakarta.validation.constraints.Size;

public record RadiologyReportRequest(
        @Size(max = 20000, message = "must be at most 20000 characters")
        String findings,

        @Size(max = 10000, message = "must be at most 10000 characters")
        String impression
) { }