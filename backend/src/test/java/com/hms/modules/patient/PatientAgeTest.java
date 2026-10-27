package com.hms.modules.patient;

import com.hms.modules.patient.service.PatientAge;
import java.time.LocalDate;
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
}
