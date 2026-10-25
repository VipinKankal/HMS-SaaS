package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.*;

public record WardRequest(
        @NotBlank @Size(min = 3, max = 100) String name,
        @NotBlank @Pattern(regexp = "(?i)^[A-Z0-9][A-Z0-9_-]{1,19}$") String code,
        @NotBlank @Pattern(regexp = "GENERAL|ICU|HDU|PEDIATRIC|MATERNITY|ISOLATION|OTHER") String wardType,
        @NotBlank @Pattern(regexp = "ACTIVE|INACTIVE") String status,
        @NotBlank @Size(max = 100) String building,
        @NotNull Integer floor,
        @NotBlank @Pattern(regexp = "ANY|MALE|FEMALE|SPECIAL") String genderPolicy,
        @Size(max = 500) String description,
        @Size(max = 1000) String internalNotes
) {
    public WardRequest(String name, String code, String wardType, String status) {
        this(name, code, wardType, status, "Legacy", 0, "ANY", null, null);
    }
}
