package com.hms.modules.patientbilling.mapper;

import com.hms.modules.patientbilling.dto.response.PatientChargeResponse;
import com.hms.modules.patientbilling.entity.PatientCharge;
public final class PatientChargeMapper {

    private PatientChargeMapper() { }

    public static PatientChargeResponse toResponse(PatientCharge entity) {
        return new PatientChargeResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getPatientId(),
                entity.getServiceId(),
                entity.getOpdVisitId(),
                entity.getAdmissionId(),
                entity.getQuantity(),
                entity.getUnitPrice(),
                entity.getGrossAmount(),
                entity.getChargeDate(),
                entity.getStatus(),
                entity.getCreatedBy(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}