package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Login-access state transition request (SUSPENDED / DISABLED / ACTIVE). */
public record StaffAccountStatusRequest(
        @NotBlank @Pattern(regexp = "SUSPENDED|DISABLED|ACTIVE") String status,
        @Size(max = 500) String reason
) { }
