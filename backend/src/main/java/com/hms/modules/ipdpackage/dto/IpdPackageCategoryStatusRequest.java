package com.hms.modules.ipdpackage.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record IpdPackageCategoryStatusRequest(
        @NotBlank @Pattern(regexp = "(?i)ACTIVE|INACTIVE|ARCHIVED") String status,
        @NotBlank @Size(max = 500) String reason
) { }
