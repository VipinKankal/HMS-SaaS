package com.hms.master.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DepartmentStatusRequest(
        @NotBlank @Size(max = 30) String status
) { }
