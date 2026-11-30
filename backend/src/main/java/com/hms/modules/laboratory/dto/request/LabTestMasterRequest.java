package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record LabTestMasterRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 200, message = "must be at most 200 characters")
        String name,

        @Size(max = 100, message = "must be at most 100 characters")
        String code,

        String description,

        UUID sampleTypeId,

        @PositiveOrZero(message = "must be zero or positive")
        BigDecimal price,

        @PositiveOrZero(message = "must be zero or positive")
        Integer turnaroundMinutes,

        @Size(max = 30, message = "must be at most 30 characters")
        String status,
        UUID categoryId,
        UUID billingUnitId,
        @PositiveOrZero(message = "must be zero or positive") java.math.BigDecimal turnaroundHours,
        @Size(max = 4000, message = "must be at most 4000 characters") String preparationInstructions,
        @Size(max = 100, message = "must be at most 100 characters") String sampleContainer,
        @Size(max = 100, message = "must be at most 100 characters") String collectionMethod,
        @Size(max = 4000, message = "must be at most 4000 characters") String patientPreparation,
        @Size(max = 1000, message = "must be at most 1000 characters") String fastingInstructions,
        @Size(max = 100, message = "must be at most 100 characters") String methodology,
        @Size(max = 2000, message = "must be at most 2000 characters") String testParameters,
        @Size(max = 100, message = "must be at most 100 characters") String measurementUnits,
        @Size(max = 2000, message = "must be at most 2000 characters") String referenceRangeConfig,
        @Size(max = 2000, message = "must be at most 2000 characters") String criticalValuePolicy,
        @Size(max = 100, message = "must be at most 100 characters") String reportingDepartment,
        @Size(max = 4000, message = "must be at most 4000 characters") String internalNotes,
        @Size(max = 30, message = "must be at most 30 characters") String priority
) {
    public LabTestMasterRequest(String name, String code, String description, UUID sampleTypeId,
                                BigDecimal price, Integer turnaroundMinutes, String status) {
        this(name, code, description, sampleTypeId, price, turnaroundMinutes, status, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null);
    }

    public LabTestMasterRequest(String name, String code, String description, UUID sampleTypeId,
                                BigDecimal price, Integer turnaroundMinutes, String status, UUID categoryId,
                                UUID billingUnitId, BigDecimal turnaroundHours, String preparationInstructions,
                                String sampleContainer, String collectionMethod, String patientPreparation,
                                String fastingInstructions, String methodology, String testParameters,
                                String measurementUnits, String referenceRangeConfig, String criticalValuePolicy,
                                String reportingDepartment, String internalNotes) {
        this(name, code, description, sampleTypeId, price, turnaroundMinutes, status, categoryId, billingUnitId,
                turnaroundHours, preparationInstructions, sampleContainer, collectionMethod, patientPreparation,
                fastingInstructions, methodology, testParameters, measurementUnits, referenceRangeConfig,
                criticalValuePolicy, reportingDepartment, internalNotes, null);
    }
}
