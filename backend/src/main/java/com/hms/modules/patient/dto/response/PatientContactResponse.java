package com.hms.modules.patient.dto.response;

import java.time.Instant;
import java.util.UUID;

public record PatientContactResponse(
        UUID id,
        UUID patientId,
        String contactType,
        String contactValue,
        Boolean isPrimary,
        Boolean verified,
        Instant createdAt,
        Instant updatedAt
) { }
