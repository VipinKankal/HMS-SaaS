package com.hms.modules.patient.dto.response;

import java.time.Instant;
import java.util.UUID;

public record PatientIdentifierResponse(
        UUID id,
        UUID patientId,
        String identifierType,
        String identifierValue,
        String issuingAuthority,
        Boolean isPrimary,
        Instant createdAt,
        Instant updatedAt
) { }
