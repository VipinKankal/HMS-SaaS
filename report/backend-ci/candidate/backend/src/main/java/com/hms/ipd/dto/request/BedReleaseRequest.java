package com.hms.ipd.dto.request;

import jakarta.validation.constraints.Size;

public record BedReleaseRequest(
        @Size(max = 500) String reason
) { }
