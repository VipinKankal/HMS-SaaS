package com.hms.modules.report.provider;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.report.dto.request.ReportFilters;
import com.hms.modules.report.service.ReportDataProvider;
/**
 * Branch-scoped outstanding bills register. Filters PatientBill where outstanding > 0.
 */
@Component
public class OutstandingReportProvider implements ReportDataProvider {

    private final PatientBillRepository patientBillRepository;

    public OutstandingReportProvider(PatientBillRepository patientBillRepository) {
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
        // Use the existing search with status filter, then filter for outstanding > 0
        Page<PatientBill> billsPage = patientBillRepository.search(
                ReportFilters.uuid(filters, "patientId"),
                ReportFilters.text(filters, "status"),
                branchId,
                pageable);

        List<Map<String, Object>> filtered = billsPage.getContent().stream()
                .map(bill -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("billNumber", bill.getBillNumber());
                    row.put("patientId", bill.getPatientId() == null ? null : bill.getPatientId().toString());
                    row.put("status", bill.getStatus());
                    row.put("grandTotal", bill.getGrandTotal());
                    row.put("paidAmount", bill.getPaidAmount());
                    row.put("outstandingAmount", bill.getOutstandingAmount());
                    row.put("issuedAt", bill.getIssuedAt() == null ? null : bill.getIssuedAt().toString());
                    row.put("createdAt", bill.getCreatedAt() == null ? null : bill.getCreatedAt().toString());
                    return row;
                })
                .filter(row -> {
                    Object outstanding = row.get("outstandingAmount");
                    return outstanding != null && new BigDecimal(outstanding.toString()).compareTo(BigDecimal.ZERO) > 0;
                })
                .collect(Collectors.toList());

        return new PageImpl<>(filtered, pageable, billsPage.getTotalElements());
    }
}