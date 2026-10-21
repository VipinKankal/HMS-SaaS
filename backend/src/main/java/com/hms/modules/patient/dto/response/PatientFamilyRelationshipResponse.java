package com.hms.modules.patient.dto.response;
import java.time.Instant;
import java.util.UUID;
public record PatientFamilyRelationshipResponse(UUID id, UUID patientId, UUID relatedPatientId, String relationshipType, String verificationStatus, Instant createdAt) {}
