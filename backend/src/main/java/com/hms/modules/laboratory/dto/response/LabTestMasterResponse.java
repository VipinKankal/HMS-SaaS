package com.hms.modules.laboratory.dto.response;

import java.time.Instant;
import java.util.UUID;

public record LabTestMasterResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        String name,
        String code,
        String description,
        UUID sampleTypeId,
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
        String internalNotes,
        UUID createdBy,
        UUID updatedBy,
        String pricingStatus,
        Integer turnaroundMinutes,
        String status,
        Instant createdAt,
        Instant updatedAt,
        Integer version,
        String priority
) { }
