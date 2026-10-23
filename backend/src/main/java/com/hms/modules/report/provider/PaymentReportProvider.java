package com.hms.modules.report.provider;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.report.dto.request.ReportFilters;
import com.hms.modules.report.service.ReportDataProvider;
/**
 * Branch-scoped patient payments register. Uses the patient payment module's search.
 */
@Component
public class PaymentReportProvider implements ReportDataProvider {

    private final PatientPaymentRepository patientPaymentRepository;

    public PaymentReportProvider(PatientPaymentRepository patientPaymentRepository) {
        this.patientPaymentRepository = patientPaymentRepository;
    }

    @Override
    public Page<Map<String, Object>> search(UUID organizationId,
                                            UUID branchId,
                                            Map<String, String> filters,
                                            Pageable pageable) {
        if (branchId == null) {
            return Page.empty(pageable);
        }
        return patientPaymentRepository.search(
                ReportFilters.uuid(filters, "patientId"),
                ReportFilters.text(filters, "status"),
                branchId,
                pageable).map(PaymentReportProvider::toRow);
    }

    private static Map<String, Object> toRow(PatientPayment payment) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("paymentId", payment.getId().toString());
        row.put("patientBillId", payment.getPatientBillId() == null ? null : payment.getPatientBillId().toString());
        row.put("patientId", payment.getPatientId() == null ? null : payment.getPatientId().toString());
        row.put("paymentMethodId", payment.getPaymentMethodId() == null ? null : payment.getPaymentMethodId().toString());
        row.put("amount", payment.getAmount());
        row.put("currencyCode", payment.getCurrencyCode());
        row.put("status", payment.getStatus());
        row.put("paidAt", payment.getPaidAt() == null ? null : payment.getPaidAt().toString());
        row.put("referenceNumber", payment.getReferenceNumber());
        row.put("createdAt", payment.getCreatedAt() == null ? null : payment.getCreatedAt().toString());
        return row;
    }
}