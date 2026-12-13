package com.hms.modules.report.provider;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientRefund;
import com.hms.modules.patientbilling.repository.PatientRefundRepository;
import com.hms.modules.report.dto.request.ReportFilters;
import com.hms.modules.report.service.ReportDataProvider;
/**
 * Branch-scoped patient refunds register. Uses the patient refund module's search.
 */
@Component
public class RefundReportProvider implements ReportDataProvider {

    private final PatientRefundRepository patientRefundRepository;

    public RefundReportProvider(PatientRefundRepository patientRefundRepository) {
        this.patientRefundRepository = patientRefundRepository;
    }

    @Override
    public Page<Map<String, Object>> search(UUID organizationId,
                                            UUID branchId,
                                            Map<String, String> filters,
                                            Pageable pageable) {
        if (branchId == null) {
            return Page.empty(pageable);
        }
        return patientRefundRepository.search(
                ReportFilters.uuid(filters, "patientId"),
                ReportFilters.text(filters, "status"),
                organizationId,
                branchId,
                true,
                true,
                pageable).map(RefundReportProvider::toRow);
    }

    private static Map<String, Object> toRow(PatientRefund refund) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("refundId", refund.getId().toString());
        row.put("patientPaymentId", refund.getPatientPaymentId() == null ? null : refund.getPatientPaymentId().toString());
        row.put("refundMethodId", refund.getRefundMethodId() == null ? null : refund.getRefundMethodId().toString());
        row.put("amount", refund.getAmount());
        row.put("reason", refund.getReason());
        row.put("status", refund.getStatus());
        row.put("requestedBy", refund.getRequestedBy() == null ? null : refund.getRequestedBy().toString());
        row.put("approvedBy", refund.getApprovedBy() == null ? null : refund.getApprovedBy().toString());
        row.put("processedAt", refund.getProcessedAt() == null ? null : refund.getProcessedAt().toString());
        row.put("createdAt", refund.getCreatedAt() == null ? null : refund.getCreatedAt().toString());
        return row;
    }
}