package com.hms.modules.report.provider;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.modules.opd.repository.OpdVisitSpecifications;
import com.hms.modules.report.dto.request.ReportFilters;
import com.hms.modules.report.service.ReportDataProvider;
/**
 * Branch-scoped OPD visit register. Reuses the OPD module's tenant-scoped search.
 */
@Component
public class OpdVisitReportProvider implements ReportDataProvider {

    private final OpdVisitRepository opdVisitRepository;

    public OpdVisitReportProvider(OpdVisitRepository opdVisitRepository) {
        this.opdVisitRepository = opdVisitRepository;
    }

    @Override
    public Page<Map<String, Object>> search(UUID organizationId,
                                            UUID branchId,
                                            Map<String, String> filters,
                                            Pageable pageable) {
        if (branchId == null) {
            return Page.empty(pageable);
        }
        var criteria = OpdVisitSpecifications.search(
                organizationId,
                branchId,
                ReportFilters.uuid(filters, "patientId"),
                ReportFilters.uuid(filters, "doctorId"),
                ReportFilters.text(filters, "status"),
                ReportFilters.instant(filters, "start"),
                ReportFilters.instant(filters, "end"));
        return opdVisitRepository.findAll(criteria, pageable).map(OpdVisitReportProvider::toRow);
    }

    private static Map<String, Object> toRow(OpdVisit visit) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("visitNumber", visit.getVisitNumber());
        row.put("patientId", visit.getPatientId() == null ? null : visit.getPatientId().toString());
        row.put("doctorId", visit.getDoctorId() == null ? null : visit.getDoctorId().toString());
        row.put("departmentId", visit.getDepartmentId() == null ? null : visit.getDepartmentId().toString());
        row.put("status", visit.getStatus());
        row.put("checkInAt", visit.getCheckInAt() == null ? null : visit.getCheckInAt().toString());
        row.put("consultationStartedAt", visit.getConsultationStartedAt() == null ? null : visit.getConsultationStartedAt().toString());
        row.put("completedAt", visit.getCompletedAt() == null ? null : visit.getCompletedAt().toString());
        row.put("createdAt", visit.getCreatedAt() == null ? null : visit.getCreatedAt().toString());
        return row;
    }
}