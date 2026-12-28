package com.hms.modules.patient;

import com.hms.modules.patient.service.PatientAge;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PatientAgeTest {
    @Test
    void calculatesCompletedCalendarYearsIncludingLeapDayBirthdays() {
        assertThat(PatientAge.completedYears(LocalDate.of(1998, 6, 15), LocalDate.of(2026, 6, 14))).isEqualTo(27);
        assertThat(PatientAge.completedYears(LocalDate.of(1998, 6, 15), LocalDate.of(2026, 6, 15))).isEqualTo(28);
        assertThat(PatientAge.completedYears(LocalDate.of(2024, 2, 29), LocalDate.of(2025, 2, 28))).isEqualTo(1);
    }

    @Test
    void rejectsFutureDateOfBirth() {
        assertThatThrownBy(() -> PatientAge.completedYears(LocalDate.of(2026, 3, 11), LocalDate.of(2026, 3, 10)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void derivesTheHospitalCalendarDateFromItsConfiguredTimezone() {
        Instant boundary = Instant.parse("2026-12-29T00:30:00Z");
        assertThat(PatientAge.dateInZone(boundary, ZoneId.of("America/Los_Angeles")))
                .isEqualTo(LocalDate.of(2026, 12, 28));
        assertThat(PatientAge.dateInZone(boundary, ZoneId.of("Asia/Kolkata")))
                .isEqualTo(LocalDate.of(2026, 12, 29));
    }
}
