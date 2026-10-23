package com.hms.modules.report.provider;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.radiology.entity.RadiologyStudy;
import com.hms.modules.radiology.repository.RadiologyStudyRepository;
import com.hms.modules.report.dto.request.ReportFilters;
import com.hms.modules.report.service.ReportDataProvider;
/**
 * Branch-scoped radiology study register. Uses the radiology module's search which requires branchId.
 */
@Component
public class RadiologyReportProvider implements ReportDataProvider {

    private final RadiologyStudyRepository radiologyStudyRepository;

    public RadiologyReportProvider(RadiologyStudyRepository radiologyStudyRepository) {
        this.radiologyStudyRepository = radiologyStudyRepository;
    }

    @Override
    public Page<Map<String, Object>> search(UUID organizationId,
                                            UUID branchId,
                                            Map<String, String> filters,
                                            Pageable pageable) {
        if (branchId == null) {
            return Page.empty(pageable);
        }
        return radiologyStudyRepository.search(
                ReportFilters.uuid(filters, "orderId"),
                ReportFilters.text(filters, "status"),
                branchId,
                pageable).map(RadiologyReportProvider::toRow);
    }

    private static Map<String, Object> toRow(RadiologyStudy study) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("studyId", study.getId().toString());
        row.put("radiologyOrderId", study.getRadiologyOrderId() == null ? null : study.getRadiologyOrderId().toString());
        row.put("modalityId", study.getModalityId() == null ? null : study.getModalityId().toString());
        row.put("status", study.getStatus());
        row.put("performedAt", study.getPerformedAt() == null ? null : study.getPerformedAt().toString());
        row.put("completedAt", study.getCompletedAt() == null ? null : study.getCompletedAt().toString());
        row.put("technicianUserId", study.getTechnicianUserId() == null ? null : study.getTechnicianUserId().toString());
        row.put("createdAt", study.getCreatedAt() == null ? null : study.getCreatedAt().toString());
        return row;
    }
}