package com.hms.modules.organization.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record HospitalSettingRequest(
        @NotBlank @Size(max = 250) String hospitalName,
        @NotBlank @Size(max = 300) String legalName,
        @Size(max = 500) String logoUrl,
        @NotBlank @Size(max = 20) String defaultLanguage,
        @NotBlank @Size(max = 100) String timezone,
        @NotBlank @Size(max = 3) String currencyCode,
        @NotBlank @Size(max = 30) String dateFormat,
        @NotBlank @Size(max = 30) String timeFormat
) { }
