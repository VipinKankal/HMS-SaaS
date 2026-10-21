package com.hms.patient.mapper;

import com.hms.patient.entity.Patient;
import com.hms.patient.PatientRequest;
import com.hms.patient.PatientResponse;
public final class PatientMapper {

    private PatientMapper() { }

    public static PatientResponse toResponse(Patient entity) {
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

    public static void apply(Patient entity, PatientRequest request) {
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
