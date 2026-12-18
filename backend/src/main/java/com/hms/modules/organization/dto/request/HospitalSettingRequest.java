package com.hms.modules.organization.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record HospitalSettingRequest(
                @Size(max = 250) String hospitalName,
                @Size(max = 300) String legalName,
                @Size(max = 500) String logoUrl,
                @Size(max = 20) String defaultLanguage,
                @Size(max = 100) String timezone,
                @Size(max = 3) String currencyCode,
                @Size(max = 30) String dateFormat,
                @Size(max = 30) String timeFormat,
                @Min(0) @Max(1440) Integer ipdPartialGraceMinutes) {
}
