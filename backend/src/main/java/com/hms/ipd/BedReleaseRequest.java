package com.hms.ipd;

import jakarta.validation.constraints.Size;

public record BedReleaseRequest(
        @Size(max = 500) String reason
) { }
