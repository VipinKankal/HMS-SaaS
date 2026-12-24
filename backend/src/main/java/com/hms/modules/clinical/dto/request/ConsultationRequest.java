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
        @Size(max = 100) List<@Valid InvestigationItemRequest> investigations
) { }