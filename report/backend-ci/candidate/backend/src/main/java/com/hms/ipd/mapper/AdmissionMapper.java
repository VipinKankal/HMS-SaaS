package com.hms.modules.ipd.mapper;

import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.entity.Admission;
public final class AdmissionMapper {

    private AdmissionMapper() { }

    public static AdmissionResponse toResponse(Admission entity) {
        return new AdmissionResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getPatientId(),
                entity.getAdmissionTypeId(),
                entity.getAdmissionNumber(),
                entity.getAdmittingDoctorId(),
                entity.getAdmittedAt(),
                entity.getDischargeAt(),
                entity.getStatus(),
                entity.getReason(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(Admission entity, AdmissionRequest request) {
        entity.setAdmissionTypeId(request.admissionTypeId());
        entity.setAdmittingDoctorId(request.admittingDoctorId());
        entity.setReason(request.reason());
    }
}
