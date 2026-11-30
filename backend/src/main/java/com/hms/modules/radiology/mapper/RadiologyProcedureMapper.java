package com.hms.modules.radiology.mapper;

import com.hms.modules.radiology.dto.request.RadiologyProcedureRequest;
import com.hms.modules.radiology.dto.response.RadiologyProcedureResponse;
import com.hms.modules.radiology.entity.RadiologyProcedure;
import com.hms.common.catalog.MasterRecordStatus;
public final class RadiologyProcedureMapper {

    private RadiologyProcedureMapper() { }

    public static RadiologyProcedureResponse toResponse(RadiologyProcedure entity) {
        return new RadiologyProcedureResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getCategoryId(),
                entity.getModalityId(),
                entity.getBodyPart(),
                entity.getImagingProtocol(),
                entity.getContrastRequirement(),
                entity.getPatientPreparation(),
                entity.getReportingTurnaround(),
                entity.getEquipmentRequirements(),
                entity.getReportingDepartment(),
                entity.getSafetyFlags(),
                entity.getEligibilityNotes(),
                entity.getDescription(),
                entity.getInternalNotes(),
                entity.getName(),
                entity.getCode(),
                entity.getPrice(),
                entity.getDurationMinutes(),
                MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion());
    }

    public static void apply(RadiologyProcedure entity, RadiologyProcedureRequest request) {
        entity.setCategoryId(request.categoryId());
        entity.setModalityId(request.modalityId());
        entity.setBodyPart(request.bodyPart());
        entity.setImagingProtocol(request.imagingProtocol());
        entity.setContrastRequirement(request.contrastRequirement());
        entity.setPatientPreparation(request.patientPreparation());
        entity.setReportingTurnaround(request.reportingTurnaround());
        entity.setEquipmentRequirements(request.equipmentRequirements());
        entity.setReportingDepartment(request.reportingDepartment());
        entity.setSafetyFlags(request.safetyFlags());
        entity.setEligibilityNotes(request.eligibilityNotes());
        entity.setDescription(request.description());
        entity.setInternalNotes(request.internalNotes());
        entity.setName(request.name());
        entity.setDurationMinutes(request.durationMinutes());
        entity.setStatus(request.status());
    }
}
