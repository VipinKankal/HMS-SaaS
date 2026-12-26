package com.hms.modules.clinical.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ConsultationResponse(
        UUID id,
        UUID opdVisitId,
        UUID doctorId,
        String chiefComplaint,
        String historyOfPresentIllness,
        String examinationNotes,
        String assessment,
        String plan,
        String status,
        Instant completedAt,
        Instant amendedAt,
        Instant createdAt,
        Instant updatedAt,
        List<InvestigationItemResponse> investigations,
        List<ConsultationMedicineResponse> medicines,
        String advice,
        ConsultationFollowUpResponse followUp
) {
    public ConsultationResponse(UUID id, UUID opdVisitId, UUID doctorId, String chiefComplaint,
            String historyOfPresentIllness, String examinationNotes, String assessment, String plan,
            String status, Instant completedAt, Instant amendedAt, Instant createdAt, Instant updatedAt,
            List<InvestigationItemResponse> investigations) {
        this(id, opdVisitId, doctorId, chiefComplaint, historyOfPresentIllness, examinationNotes,
                assessment, plan, status, completedAt, amendedAt, createdAt, updatedAt,
                investigations, List.of(), plan, null);
    }
}