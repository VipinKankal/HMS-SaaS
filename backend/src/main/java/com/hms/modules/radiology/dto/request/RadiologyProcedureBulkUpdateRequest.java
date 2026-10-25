package com.hms.modules.radiology.dto.request;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record RadiologyProcedureBulkUpdateRequest(
        @NotNull(message = "must not be null") UUID id,
        @NotNull(message = "must not be null") Integer version,
        String name,
        String code,
        UUID categoryId,
        UUID modalityId,
        String bodyPart,
        String imagingProtocol,
        String contrastRequirement,
        String patientPreparation,
        Integer durationMinutes,
        String reportingTurnaround,
        String equipmentRequirements,
        String reportingDepartment,
        String safetyFlags,
        String eligibilityNotes,
        String description,
        String internalNotes,
        BigDecimal price,
        String status
) { }
