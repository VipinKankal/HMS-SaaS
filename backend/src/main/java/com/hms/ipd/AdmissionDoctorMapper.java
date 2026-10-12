package com.hms.ipd;

final class AdmissionDoctorMapper {

    private AdmissionDoctorMapper() { }

    static AdmissionDoctorResponse toResponse(AdmissionDoctor entity) {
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
