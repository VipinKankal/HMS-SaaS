package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;

public record SiteVisitScheduleRequest(
        @NotNull @FutureOrPresent LocalDate visitDate,
        @NotNull LocalTime visitTime
) { }
