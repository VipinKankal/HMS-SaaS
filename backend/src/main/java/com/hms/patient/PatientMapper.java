package com.hms.patient;

final class PatientMapper {

    private PatientMapper() { }

    static PatientResponse toResponse(Patient entity) {
        return new PatientResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getUhid(),
                entity.getFirstName(),
                entity.getMiddleName(),
                entity.getLastName(),
                entity.getDateOfBirth(),
                entity.getGenderId(),
                entity.getBloodGroupId(),
                entity.getMaritalStatus(),
                entity.getOccupation(),
                entity.getStatus(),
                entity.getDeceasedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(Patient entity, PatientRequest request) {
        entity.setFirstName(request.firstName());
        entity.setMiddleName(request.middleName());
        entity.setLastName(request.lastName());
        entity.setDateOfBirth(request.dateOfBirth());
        entity.setGenderId(request.genderId());
        entity.setBloodGroupId(request.bloodGroupId());
        entity.setMaritalStatus(request.maritalStatus());
        entity.setOccupation(request.occupation());
    }
}
