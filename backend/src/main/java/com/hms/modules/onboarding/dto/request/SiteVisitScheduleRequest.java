package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

public record SiteVisitScheduleRequest(
        @NotBlank @Size(max = 200) String personName,
        @NotNull @FutureOrPresent LocalDate visitDate,
        @NotNull LocalTime visitTime
) { }
