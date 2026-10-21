package com.hms.modules.receptionist.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Kept in the request body so sensitive identity data is not placed in URLs. */
public record AadhaarLookupRequest(
        @NotBlank @Pattern(regexp = "[0-9 ]{12,14}") String aadhaarNumber
) { }
