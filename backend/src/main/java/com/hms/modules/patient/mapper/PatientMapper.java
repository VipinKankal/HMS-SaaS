package com.hms.modules.patient.mapper;

import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.dto.request.PatientRequest;
import com.hms.modules.patient.dto.response.PatientResponse;
import java.time.Instant;
public final class PatientMapper {

    private PatientMapper() { }

    public static PatientResponse toResponse(Patient entity) {
        return toResponse(entity, null);
    }

    public static PatientResponse toResponse(Patient entity, String mobileNumber) {
        return toResponse(entity, mobileNumber, null);
    }

    public static PatientResponse toResponse(Patient entity, String mobileNumber, Instant lastVisitAt) {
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
                entity.getUpdatedAt(),
                entity.getRegistrationMode(),
                mobileNumber,
                lastVisitAt);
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
        if (request.registrationMode() != null) {
            entity.setRegistrationMode(request.registrationMode().toUpperCase(java.util.Locale.ROOT));
        }
    }
}
