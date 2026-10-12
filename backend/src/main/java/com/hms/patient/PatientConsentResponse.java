package com.hms.patient;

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
