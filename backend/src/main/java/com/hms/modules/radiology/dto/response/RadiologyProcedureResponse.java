package com.hms.modules.radiology.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record RadiologyProcedureResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID categoryId,
        UUID modalityId,
        String bodyPart,
        String imagingProtocol,
        String contrastRequirement,
        String patientPreparation,
        String reportingTurnaround,
        String equipmentRequirements,
        String reportingDepartment,
        String safetyFlags,
        String eligibilityNotes,
        String description,
        String internalNotes,
        String name,
        String code,
        BigDecimal price,
        Integer durationMinutes,
        String status,
        Instant createdAt,
        Instant updatedAt,
        Integer version
) { }
