package com.hms.modules.ipdpackage.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record IpdPackageCategoryRequest(
        @NotBlank @Size(max = 50) String name,
        @Size(max = 500) String description,
        @Pattern(regexp = "(?i)ACTIVE|INACTIVE") String status
) { }
