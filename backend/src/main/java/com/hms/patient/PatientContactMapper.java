package com.hms.patient;

final class PatientContactMapper {

    private PatientContactMapper() { }

    static PatientContactResponse toResponse(PatientContact entity) {
        return new PatientContactResponse(
                entity.getId(),
                entity.getPatientId(),
                entity.getContactType(),
                entity.getContactValue(),
                entity.getIsPrimary(),
                entity.getVerified(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(PatientContact entity, PatientContactRequest request) {
        entity.setContactType(request.contactType());
        entity.setContactValue(request.contactValue());
        entity.setIsPrimary(request.isPrimary());
        entity.setVerified(request.verified());
    }
}
