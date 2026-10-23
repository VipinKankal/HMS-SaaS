package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record BranchVisitScheduleRequest(
        @NotNull @FutureOrPresent LocalDate visitDate,
        @Size(max = 2000) String notes,
        @NotBlank @Size(max = 200) String assignedVerificationPerson
) { }
