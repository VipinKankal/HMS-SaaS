package com.hms.modules.patientbilling.mapper;

import com.hms.modules.patientbilling.entity.PatientBillItem;
import com.hms.modules.patientbilling.dto.response.PatientBillItemResponse;
public final class PatientBillItemMapper {

    private PatientBillItemMapper() { }

    public static PatientBillItemResponse toResponse(PatientBillItem entity) {
        return new PatientBillItemResponse(
                entity.getId(),
                entity.getPatientBillId(),
                entity.getPatientChargeId(),
                entity.getServiceNameSnapshot(),
                entity.getQuantity(),
                entity.getUnitPrice(),
                entity.getGrossAmount(),
                entity.getDiscountAmount(),
                entity.getTaxableAmount(),
                entity.getTaxAmount(),
                entity.getTotalAmount(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
