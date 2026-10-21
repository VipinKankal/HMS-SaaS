package com.hms.modules.opd.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OpdVisitStatusRequest(
        @NotBlank @Size(max = 40) String status
) { }