package com.hms.modules.clinical.mapper;

import com.hms.modules.clinical.dto.request.ConsultationRequest;
import com.hms.modules.clinical.dto.response.ConsultationResponse;
import com.hms.modules.clinical.entity.Consultation;
public final class ConsultationMapper {

    private ConsultationMapper() { }

    public static ConsultationResponse toResponse(Consultation entity) {
        return new ConsultationResponse(
                entity.getId(),
                entity.getOpdVisitId(),
                entity.getDoctorId(),
                entity.getChiefComplaint(),
                entity.getHistoryOfPresentIllness(),
                entity.getExaminationNotes(),
                entity.getAssessment(),
                entity.getPlan(),
                entity.getStatus(),
                entity.getCompletedAt(),
                entity.getAmendedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(Consultation entity, ConsultationRequest request) {
        entity.setDoctorId(request.doctorId());
        entity.setChiefComplaint(request.chiefComplaint());
        entity.setHistoryOfPresentIllness(request.historyOfPresentIllness());
        entity.setExaminationNotes(request.examinationNotes());
        entity.setAssessment(request.assessment());
        entity.setPlan(request.plan());
        entity.setStatus(request.status());
    }
}