package com.hms.patient.mapper;

import com.hms.patient.dto.request.PatientContactRequest;
import com.hms.patient.dto.response.PatientContactResponse;
import com.hms.patient.entity.PatientContact;
public final class PatientContactMapper {

    private PatientContactMapper() { }

    public static PatientContactResponse toResponse(PatientContact entity) {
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

    public static void apply(PatientContact entity, PatientContactRequest request) {
        entity.setContactType(request.contactType());
        entity.setContactValue(request.contactValue());
        entity.setIsPrimary(request.isPrimary());
        entity.setVerified(request.verified());
    }
}
