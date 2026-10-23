package com.hms.modules.report.provider;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.report.dto.request.ReportFilters;
import com.hms.modules.report.service.ReportDataProvider;
/**
 * Branch-scoped patient billing register. Uses the patient billing module's search.
 */
@Component
public class PatientBillingReportProvider implements ReportDataProvider {

    private final PatientBillRepository patientBillRepository;

    public PatientBillingReportProvider(PatientBillRepository patientBillRepository) {
        this.patientBillRepository = patientBillRepository;
    }

    @Override
    public Page<Map<String, Object>> search(UUID organizationId,
                                            UUID branchId,
                                            Map<String, String> filters,
                                            Pageable pageable) {
        if (branchId == null) {
            return Page.empty(pageable);
        }
        return patientBillRepository.search(
                ReportFilters.uuid(filters, "patientId"),
                ReportFilters.text(filters, "status"),
                branchId,
                pageable).map(PatientBillingReportProvider::toRow);
    }

    private static Map<String, Object> toRow(PatientBill bill) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("billNumber", bill.getBillNumber());
        row.put("patientId", bill.getPatientId() == null ? null : bill.getPatientId().toString());
        row.put("status", bill.getStatus());
        row.put("grossAmount", bill.getGrossAmount());
        row.put("discountAmount", bill.getDiscountAmount());
        row.put("taxAmount", bill.getTaxAmount());
        row.put("grandTotal", bill.getGrandTotal());
        row.put("paidAmount", bill.getPaidAmount());
        row.put("outstandingAmount", bill.getOutstandingAmount());
        row.put("issuedAt", bill.getIssuedAt() == null ? null : bill.getIssuedAt().toString());
        row.put("createdAt", bill.getCreatedAt() == null ? null : bill.getCreatedAt().toString());
        return row;
    }
}