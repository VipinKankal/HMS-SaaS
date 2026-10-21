package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Manual onboarding checklist task update (only non-derived tasks are permitted). */
public record StaffChecklistUpdateRequest(
        @NotBlank @Pattern(regexp = "ORIENTATION") String task,
        @NotNull Boolean completed
) { }
