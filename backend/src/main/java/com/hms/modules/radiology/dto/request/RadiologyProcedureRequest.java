package com.hms.modules.radiology.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record RadiologyProcedureRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 150, message = "must be at most 150 characters")
        String name,

        @NotBlank(message = "must not be blank")
        @Size(max = 100, message = "must be at most 100 characters")
        String code,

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

        // Kept for request compatibility; catalog services intentionally ignore it.
        BigDecimal price,

        Integer durationMinutes,

        @Size(max = 30, message = "must be at most 30 characters")
        String status
) { }
