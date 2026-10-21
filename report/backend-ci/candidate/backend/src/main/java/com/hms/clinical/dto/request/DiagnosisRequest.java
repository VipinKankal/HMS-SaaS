package com.hms.modules.clinical.dto.request;

import jakarta.validation.constraints.Size;

import java.util.UUID;

public record DiagnosisRequest(
        UUID diagnosisMasterId,
        @Size(max = 100) String codeSnapshot,
        @Size(max = 250) String nameSnapshot,
        @Size(max = 50) String diagnosisType,
        @Size(max = 30) String status
) { }