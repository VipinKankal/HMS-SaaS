package com.hms.modules.appointment.dto.response;

import java.time.Instant;

public record AvailableAppointmentSlotResponse(Instant startAt, Instant endAt) {}
