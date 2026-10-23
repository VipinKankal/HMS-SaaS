package com.hms.modules.report.provider;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.report.dto.request.ReportFilters;
import com.hms.modules.report.service.ReportDataProvider;
/**
 * Organization-scoped patient register (§19, §42). Reuses the patient module's tenant-scoped
 * search so report rows follow the same isolation rules as the patient API.
 */
@Component
public class PatientRegisterProvider implements ReportDataProvider {

    private final PatientRepository patientRepository;

    public PatientRegisterProvider(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    @Override
    public Page<Map<String, Object>> search(UUID organizationId,
                                            UUID branchId,
                                            Map<String, String> filters,
                                            Pageable pageable) {
        return patientRepository.search(
                organizationId,
                ReportFilters.text(filters, "q"),
                ReportFilters.text(filters, "uhid"),
                ReportFilters.text(filters, "status"),
                ReportFilters.uuid(filters, "genderId"),
                ReportFilters.date(filters, "dateOfBirth"),
                pageable).map(PatientRegisterProvider::toRow);
    }

    private static Map<String, Object> toRow(Patient patient) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("uhid", patient.getUhid());
        row.put("firstName", patient.getFirstName());
        row.put("lastName", patient.getLastName());
        row.put("dateOfBirth", patient.getDateOfBirth() == null ? null : patient.getDateOfBirth().toString());
        row.put("genderId", patient.getGenderId() == null ? null : patient.getGenderId().toString());
        row.put("status", patient.getStatus());
        row.put("createdAt", patient.getCreatedAt() == null ? null : patient.getCreatedAt().toString());
        return row;
    }
}
