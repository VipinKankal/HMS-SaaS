package com.hms.modules.clinical.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;

import java.util.List;
import java.util.UUID;

public record ConsultationRequest(
        @NotNull UUID doctorId,
        @Size(max = 2000) String chiefComplaint,
        @Size(max = 2000) String historyOfPresentIllness,
        @Size(max = 2000) String examinationNotes,
        @Size(max = 2000) String assessment,
        @Size(max = 2000) String plan,
        @Size(max = 30) String status,
        @Size(max = 100) List<@Valid InvestigationItemRequest> investigations,
        @Size(max = 100) List<@Valid ConsultationMedicineRequest> medicines,
        @Size(max = 2000) String advice,
        @Valid ConsultationFollowUpRequest followUp
) {
    public ConsultationRequest(UUID doctorId, String chiefComplaint, String historyOfPresentIllness,
            String examinationNotes, String assessment, String plan, String status,
            List<InvestigationItemRequest> investigations) {
        this(doctorId, chiefComplaint, historyOfPresentIllness, examinationNotes, assessment, plan,
                status, investigations, null, null, null);
    }
}