package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;

/** Update a staff document's verification status and optional expiry date. */
public record StaffDocumentVerifyRequest(
        @NotBlank @Pattern(regexp = "UNVERIFIED|VERIFIED|REJECTED") String verificationStatus,
        Instant expiresAt
) { }
