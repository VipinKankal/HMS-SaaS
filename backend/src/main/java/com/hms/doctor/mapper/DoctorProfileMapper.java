package com.hms.doctor.mapper;

import com.hms.doctor.dto.request.DoctorProfileRequest;
import com.hms.doctor.dto.response.DoctorProfileResponse;
import com.hms.doctor.entity.DoctorProfile;
public final class DoctorProfileMapper {

    private DoctorProfileMapper() {
    }

    public static DoctorProfileResponse toResponse(DoctorProfile entity) {
        return new DoctorProfileResponse(
                entity.getId(),
                entity.getUserId(),
                entity.getMedicalRegistrationNumber(),
                entity.getSpecialization(),
                entity.getQualification(),
                entity.getExperienceYears(),
                entity.getConsultationDurationMinutes(),
                entity.getBio(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(DoctorProfile entity, DoctorProfileRequest request) {
        entity.setUserId(request.userId());
        entity.setMedicalRegistrationNumber(request.medicalRegistrationNumber());
        entity.setSpecialization(request.specialization());
        entity.setQualification(request.qualification());
        entity.setExperienceYears(request.experienceYears());
        entity.setConsultationDurationMinutes(request.consultationDurationMinutes());
        entity.setBio(request.bio());
        entity.setStatus(request.status());
    }
}