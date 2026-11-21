package com.hms.modules.ipdpackage.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record IpdPackageCategoryStatusRequest(
        @NotBlank @Pattern(regexp = "(?i)ACTIVE|INACTIVE") String status
) { }
