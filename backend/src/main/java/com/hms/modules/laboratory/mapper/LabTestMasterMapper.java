package com.hms.modules.laboratory.mapper;

import com.hms.modules.laboratory.dto.request.LabTestMasterRequest;
import com.hms.modules.laboratory.dto.response.LabTestMasterResponse;
import com.hms.modules.laboratory.entity.LabTestMaster;
import com.hms.common.catalog.MasterRecordStatus;
public final class LabTestMasterMapper {

    private LabTestMasterMapper() { }

    public static LabTestMasterResponse toResponse(LabTestMaster entity) {
        return new LabTestMasterResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getName(),
                entity.getCode(),
                entity.getDescription(),
                entity.getSampleTypeId(),
                entity.getCategoryId(), entity.getBillingUnitId(), entity.getTurnaroundHours(),
                entity.getPreparationInstructions(), entity.getSampleContainer(), entity.getCollectionMethod(),
                entity.getPatientPreparation(), entity.getFastingInstructions(), entity.getMethodology(),
                entity.getTestParameters(), entity.getMeasurementUnits(), entity.getReferenceRangeConfig(),
                entity.getCriticalValuePolicy(), entity.getReportingDepartment(), entity.getInternalNotes(),
                entity.getCreatedBy(), entity.getUpdatedBy(),
                entity.getPrice() == null || entity.getPrice().signum() <= 0 ? "PRICING_PENDING" : "LEGACY_PRICE_REVIEW",
                entity.getTurnaroundMinutes(),
                MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion(),
                entity.getPriority());
    }

    public static void apply(LabTestMaster entity, LabTestMasterRequest request) {
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setSampleTypeId(request.sampleTypeId());
        entity.setTurnaroundMinutes(request.turnaroundMinutes());
        entity.setStatus(request.status());
        entity.setCategoryId(request.categoryId());
        entity.setBillingUnitId(request.billingUnitId());
        entity.setTurnaroundHours(request.turnaroundHours());
        entity.setPreparationInstructions(request.preparationInstructions());
        entity.setSampleContainer(request.sampleContainer());
        entity.setCollectionMethod(request.collectionMethod());
        entity.setPatientPreparation(request.patientPreparation());
        entity.setFastingInstructions(request.fastingInstructions());
        entity.setMethodology(request.methodology());
        entity.setTestParameters(request.testParameters());
        entity.setMeasurementUnits(request.measurementUnits());
        entity.setReferenceRangeConfig(request.referenceRangeConfig());
        entity.setCriticalValuePolicy(request.criticalValuePolicy());
        entity.setReportingDepartment(request.reportingDepartment());
        entity.setInternalNotes(request.internalNotes());
        entity.setPriority(request.priority());
    }
}
