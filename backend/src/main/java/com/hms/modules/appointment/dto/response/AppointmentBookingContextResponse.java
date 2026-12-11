package com.hms.modules.appointment.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;

public record AppointmentBookingContextResponse(
        String timezone,
        LocalDate currentDate,
        LocalTime currentTime) {
}
