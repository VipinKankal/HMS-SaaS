package com.hms.ipd.mapper;

import com.hms.ipd.dto.request.AdmissionRequest;
import com.hms.ipd.dto.response.AdmissionResponse;
import com.hms.ipd.entity.Admission;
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
