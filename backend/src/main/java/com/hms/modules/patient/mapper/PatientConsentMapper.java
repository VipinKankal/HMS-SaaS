package com.hms.modules.patient.mapper;

import com.hms.modules.patient.dto.request.PatientConsentRequest;
import com.hms.modules.patient.dto.response.PatientConsentResponse;
import com.hms.modules.patient.entity.PatientConsent;
public final class PatientConsentMapper {

    private PatientConsentMapper() { }

    public static PatientConsentResponse toResponse(PatientConsent entity) {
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

    public static void apply(PatientConsent entity, PatientConsentRequest request) {
        entity.setConsentType(request.consentType());
        entity.setConsentVersion(request.consentVersion());
        entity.setEvidenceDocumentId(request.evidenceDocumentId());
    }
}
