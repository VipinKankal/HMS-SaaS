package com.hms.modules.patientbilling.mapper;

import java.math.BigDecimal;
import java.util.List;

import com.hms.modules.patientbilling.dto.response.PatientBillResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.dto.response.PatientBillItemResponse;
import com.hms.modules.patientbilling.dto.response.PatientDiscountResponse;
import com.hms.modules.patientbilling.dto.response.PatientTaxRecordResponse;
public final class PatientBillMapper {

    private PatientBillMapper() { }

    public static PatientBillResponse toResponse(PatientBill entity,
                                          List<PatientBillItemResponse> items,
                                          List<PatientDiscountResponse> discounts,
                                          List<PatientTaxRecordResponse> taxes,
                                          BigDecimal creditBalance,
                                          String department) {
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
                entity.getOutstandingAmount() == null
                        ? null : entity.getOutstandingAmount().max(BigDecimal.ZERO),
                creditBalance,
                entity.getIssuedAt(),
                items,
                discounts,
                taxes,
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                department);
    }
}