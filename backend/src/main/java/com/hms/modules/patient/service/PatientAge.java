package com.hms.modules.patient.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;

/** Date-only age calculation shared by patient-facing responses. */
public final class PatientAge {
    private PatientAge() { }

    public static int completedYears(LocalDate dateOfBirth, LocalDate referenceDate) {
        if (dateOfBirth == null || referenceDate == null || dateOfBirth.isAfter(referenceDate)) {
            throw new IllegalArgumentException("Date of birth must not be after the reference date");
        }
        LocalDate anniversary = LocalDate.of(referenceDate.getYear(), dateOfBirth.getMonth(),
                Math.min(dateOfBirth.getDayOfMonth(), YearMonth.of(referenceDate.getYear(), dateOfBirth.getMonth()).lengthOfMonth()));
        return referenceDate.isBefore(anniversary)
                ? referenceDate.getYear() - dateOfBirth.getYear() - 1
                : referenceDate.getYear() - dateOfBirth.getYear();
    }

    public static LocalDate dateInZone(Instant instant, ZoneId zone) {
        return Objects.requireNonNull(instant, "instant").atZone(Objects.requireNonNull(zone, "zone")).toLocalDate();
    }
}
