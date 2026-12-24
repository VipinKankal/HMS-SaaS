package com.hms.modules.doctor.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DoctorPortalPatientResponse(
        String id,
        UUID patientId,
        String name,
        Integer age,
        String gender,
        String phone,
        String department,
        Instant lastVisit,
        String status
) {
}
