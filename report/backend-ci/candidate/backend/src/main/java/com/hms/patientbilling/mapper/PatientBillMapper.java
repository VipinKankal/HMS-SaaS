package com.hms.patientbilling.mapper;

import java.util.List;

import com.hms.patientbilling.dto.response.PatientBillResponse;
import com.hms.patientbilling.entity.PatientBill;
import com.hms.patientbilling.PatientBillItemResponse;
import com.hms.patientbilling.PatientDiscountResponse;
import com.hms.patientbilling.PatientTaxRecordResponse;
public final class PatientBillMapper {

    private PatientBillMapper() { }

    public static PatientBillResponse toResponse(PatientBill entity,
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