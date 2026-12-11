package com.hms.modules.doctor.dto.response;

import java.util.UUID;

public record DoctorBookingOptionResponse(
        UUID doctorId,
        String firstName,
        String middleName,
        String lastName,
        String qualification,
        Integer consultationDurationMinutes
) {
}
