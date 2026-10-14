package com.hms.ipd.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdmissionStatusRequest(
        @NotBlank @Size(max = 30) String status
) { }
