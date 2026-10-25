package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record BulkRoomRequest(
        @NotNull UUID wardId,
        @NotBlank @Size(max = 40) @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9 _/-]*") String prefix,
        @NotNull @Min(1) Integer startingNumber,
        @NotNull @Min(1) @Max(25) Integer count,
        @NotBlank @Pattern(regexp = "GENERAL|SEMI_PRIVATE|PRIVATE|DELUXE|ICU|HDU|ISOLATION") String roomType,
        @NotNull @Min(1) @Max(50) Integer capacity,
        @Pattern(regexp = "ANY|MALE|FEMALE|PEDIATRIC|MATERNITY") String eligibility,
        @Pattern(regexp = "ACTIVE|INACTIVE") String status,
        @Size(max = 150) String location,
        @Size(max = 250) String facilities,
        @Size(max = 2000) String notes
) { }
