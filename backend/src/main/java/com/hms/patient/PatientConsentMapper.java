package com.hms.patient;

final class PatientConsentMapper {

    private PatientConsentMapper() { }

    static PatientConsentResponse toResponse(PatientConsent entity) {
        return new PatientConsentResponse(
                entity.getId(),
                entity.getPatientId(),
                entity.getConsentType(),
                entity.getConsentVersion(),
                entity.getStatus(),
                entity.getConsentedAt(),
                entity.getRevokedAt(),
                entity.getCapturedBy(),
                entity.getEvidenceDocumentId(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(PatientConsent entity, PatientConsentRequest request) {
        entity.setConsentType(request.consentType());
        entity.setConsentVersion(request.consentVersion());
        entity.setEvidenceDocumentId(request.evidenceDocumentId());
    }
}
