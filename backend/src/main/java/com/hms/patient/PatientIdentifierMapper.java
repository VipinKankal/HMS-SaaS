package com.hms.patient;

final class PatientIdentifierMapper {

    private PatientIdentifierMapper() { }

    static PatientIdentifierResponse toResponse(PatientIdentifier entity) {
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

    static void apply(PatientIdentifier entity, PatientIdentifierRequest request) {
        entity.setIdentifierType(request.identifierType());
        entity.setIdentifierValue(request.identifierValue());
        entity.setIssuingAuthority(request.issuingAuthority());
        entity.setIsPrimary(request.isPrimary());
    }
}
