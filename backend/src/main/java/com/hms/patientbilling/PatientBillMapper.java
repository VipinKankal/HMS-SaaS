package com.hms.patientbilling;

import java.util.List;

final class PatientBillMapper {

    private PatientBillMapper() { }

    static PatientBillResponse toResponse(PatientBill entity,
                                          List<PatientBillItemResponse> items,
                                          List<PatientDiscountResponse> discounts,
                                          List<PatientTaxRecordResponse> taxes) {
        return new PatientBillResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getPatientId(),
                entity.getBillNumber(),
                entity.getStatus(),
                entity.getGrossAmount(),
                entity.getDiscountAmount(),
                entity.getTaxableAmount(),
                entity.getTaxAmount(),
                entity.getRoundOff(),
                entity.getGrandTotal(),
                entity.getPaidAmount(),
                entity.getOutstandingAmount(),
                entity.getIssuedAt(),
                items,
                discounts,
                taxes,
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}