package com.hms.modules.patient.mapper;

import com.hms.modules.patient.dto.request.PatientIdentifierRequest;
import com.hms.modules.patient.dto.response.PatientIdentifierResponse;
import com.hms.modules.patient.entity.PatientIdentifier;
public final class PatientIdentifierMapper {

    private PatientIdentifierMapper() { }

    public static PatientIdentifierResponse toResponse(PatientIdentifier entity) {
        return new PatientIdentifierResponse(
                entity.getId(),
                entity.getPatientId(),
                entity.getIdentifierType(),
                entity.getIdentifierValue(),
                entity.getIssuingAuthority(),
                entity.getIsPrimary(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(PatientIdentifier entity, PatientIdentifierRequest request) {
        entity.setIdentifierType(request.identifierType());
        entity.setIdentifierValue(request.identifierValue());
        entity.setIssuingAuthority(request.issuingAuthority());
        entity.setIsPrimary(request.isPrimary());
    }
}
