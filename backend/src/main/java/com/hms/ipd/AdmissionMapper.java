package com.hms.ipd;

final class AdmissionMapper {

    private AdmissionMapper() { }

    static AdmissionResponse toResponse(Admission entity) {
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

    static void apply(Admission entity, AdmissionRequest request) {
        entity.setAdmissionTypeId(request.admissionTypeId());
        entity.setAdmittingDoctorId(request.admittingDoctorId());
        entity.setReason(request.reason());
    }
}
