package com.hms.modules.report.provider;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.report.dto.request.ReportFilters;
import com.hms.modules.report.service.ReportDataProvider;
/**
 * Organization/branch-scoped IPD admission register. Uses the new searchByOrgAndBranch query.
 */
@Component
public class AdmissionReportProvider implements ReportDataProvider {

    private final AdmissionRepository admissionRepository;

    public AdmissionReportProvider(AdmissionRepository admissionRepository) {
        this.admissionRepository = admissionRepository;
    }

    @Override
    public Page<Map<String, Object>> search(UUID organizationId,
                                            UUID branchId,
                                            Map<String, String> filters,
                                            Pageable pageable) {
        return admissionRepository.searchByOrgAndBranch(
                organizationId,
                branchId,
                ReportFilters.text(filters, "status"),
                ReportFilters.uuid(filters, "patientId"),
                ReportFilters.uuid(filters, "admissionTypeId"),
                pageable).map(AdmissionReportProvider::toRow);
    }

    private static Map<String, Object> toRow(Admission admission) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("admissionNumber", admission.getAdmissionNumber());
        row.put("patientId", admission.getPatientId() == null ? null : admission.getPatientId().toString());
        row.put("admissionTypeId", admission.getAdmissionTypeId() == null ? null : admission.getAdmissionTypeId().toString());
        row.put("admissionTypeCode", admission.getAdmissionTypeCode());
        row.put("admittingDoctorId", admission.getAdmittingDoctorId() == null ? null : admission.getAdmittingDoctorId().toString());
        row.put("admittedAt", admission.getAdmittedAt() == null ? null : admission.getAdmittedAt().toString());
        row.put("dischargeAt", admission.getDischargeAt() == null ? null : admission.getDischargeAt().toString());
        row.put("status", admission.getStatus());
        row.put("reason", admission.getReason());
        row.put("createdAt", admission.getCreatedAt() == null ? null : admission.getCreatedAt().toString());
        return row;
    }
}