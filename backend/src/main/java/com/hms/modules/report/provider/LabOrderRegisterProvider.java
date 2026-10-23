package com.hms.modules.report.provider;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.repository.LabOrderRepository;
import com.hms.modules.report.dto.request.ReportFilters;
import com.hms.modules.report.service.ReportDataProvider;
/**
 * Branch-scoped laboratory order register (§30, §42). Reuses the laboratory module's branch-scoped
 * search; when no branch context is present the report yields no rows rather than widening scope.
 */
@Component
public class LabOrderRegisterProvider implements ReportDataProvider {

    private final LabOrderRepository labOrderRepository;

    public LabOrderRegisterProvider(LabOrderRepository labOrderRepository) {
        this.labOrderRepository = labOrderRepository;
    }

    @Override
    public Page<Map<String, Object>> search(UUID organizationId,
                                            UUID branchId,
                                            Map<String, String> filters,
                                            Pageable pageable) {
        if (branchId == null) {
            return Page.empty(pageable);
        }
        return labOrderRepository.search(
                ReportFilters.uuid(filters, "patientId"),
                ReportFilters.text(filters, "status"),
                branchId,
                pageable).map(LabOrderRegisterProvider::toRow);
    }

    private static Map<String, Object> toRow(LabOrder order) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("orderNumber", order.getOrderNumber());
        row.put("patientId", order.getPatientId() == null ? null : order.getPatientId().toString());
        row.put("status", order.getStatus());
        row.put("priority", order.getPriority());
        row.put("orderedAt", order.getOrderedAt() == null ? null : order.getOrderedAt().toString());
        row.put("createdAt", order.getCreatedAt() == null ? null : order.getCreatedAt().toString());
        return row;
    }
}
