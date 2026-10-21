package com.hms.modules.ipd.mapper;

import com.hms.modules.ipd.dto.response.AdmissionDoctorResponse;
import com.hms.modules.ipd.entity.AdmissionDoctor;
public final class AdmissionDoctorMapper {

    private AdmissionDoctorMapper() { }

    public static AdmissionDoctorResponse toResponse(AdmissionDoctor entity) {
        return new AdmissionDoctorResponse(
                entity.getId(),
                entity.getAdmissionId(),
                entity.getDoctorId(),
                entity.getRoleType(),
                entity.getIsPrimary(),
                entity.getAssignedAt(),
                entity.getRemovedAt(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
