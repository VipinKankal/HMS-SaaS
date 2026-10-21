package com.hms.modules.patient.dto.response;

import java.time.Instant;
import java.util.UUID;

public record PatientConsentResponse(
        UUID id,
        UUID patientId,
        String consentType,
        String consentVersion,
        String status,
        Instant consentedAt,
        Instant revokedAt,
        UUID capturedBy,
        UUID evidenceDocumentId,
        Instant createdAt,
        Instant updatedAt
) { }
