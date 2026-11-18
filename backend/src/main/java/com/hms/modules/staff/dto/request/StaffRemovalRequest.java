package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Required audit reason for retaining a staff record while revoking its access. */
public record StaffRemovalRequest(@NotBlank @Size(max = 500) String reason) { }
