package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record LabTestMasterBulkUpdateRequest(
        @NotNull(message = "must not be null") UUID id,
        @NotNull(message = "must not be null") Integer version,
        String name,
        String code,
        String description,
        UUID sampleTypeId,
        BigDecimal price,
        Integer turnaroundMinutes,
        String status,
        UUID categoryId,
        UUID billingUnitId,
        java.math.BigDecimal turnaroundHours,
        String preparationInstructions,
        String sampleContainer,
        String collectionMethod,
        String patientPreparation,
        String fastingInstructions,
        String methodology,
        String testParameters,
        String measurementUnits,
        String referenceRangeConfig,
        String criticalValuePolicy,
        String reportingDepartment,
        String internalNotes
) { }
