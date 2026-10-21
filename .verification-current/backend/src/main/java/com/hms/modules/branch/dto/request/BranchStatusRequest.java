package com.hms.modules.branch.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BranchStatusRequest(
        @NotBlank @Size(max = 30) String status
) { }
