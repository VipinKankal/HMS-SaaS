package com.hms.modules.patient.mapper;

import com.hms.modules.patient.dto.request.PatientIdentifierRequest;
import com.hms.modules.patient.dto.response.PatientIdentifierResponse;
import com.hms.modules.patient.entity.PatientIdentifier;
public final class PatientIdentifierMapper {

    private PatientIdentifierMapper() { }

    public static PatientIdentifierResponse toResponse(PatientIdentifier entity) {
        return toResponse(entity, false);
    }

    public static PatientIdentifierResponse toResponse(PatientIdentifier entity, boolean reveal) {
        return new PatientIdentifierResponse(
                entity.getId(),
                entity.getPatientId(),
                entity.getIdentifierType(),
                reveal ? entity.getIdentifierValue() : mask(entity.getIdentifierValue()),
                entity.getIssuingAuthority(),
                entity.getIsPrimary(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    private static String mask(String value) {
        if (value == null || value.isEmpty()) return value;
        if (value.length() <= 4) return "*".repeat(value.length());
        return "*".repeat(value.length() - 4) + value.substring(value.length() - 4);
    }

    public static void apply(PatientIdentifier entity, PatientIdentifierRequest request) {
        entity.setIdentifierType(request.identifierType());
        entity.setIdentifierValue(request.identifierValue());
        entity.setIssuingAuthority(request.issuingAuthority());
        entity.setIsPrimary(request.isPrimary());
    }
}
