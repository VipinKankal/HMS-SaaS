package com.hms.modules.receptionist.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.patient.dto.response.PatientResponse;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.mapper.PatientMapper;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/** Reception-only exact lookups. Identifier values are never returned or added to audit snapshots. */
@Service
public class ReceptionistPatientLookupService {
    private final PatientRepository patients;
    private final AuthorizationService authorization;
    private final AuditService audit;

    public ReceptionistPatientLookupService(PatientRepository patients, AuthorizationService authorization, AuditService audit) {
        this.patients = patients;
        this.authorization = authorization;
        this.audit = audit;
    }

    @Transactional
    public PatientResponse byHospitalPatientId(String hospitalPatientId) {
        requireReceptionLookupPermission();
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        Patient patient = patients.findFirstByOrganizationIdAndBranchIdAndUhidIgnoreCase(
                        organizationId, branchId, hospitalPatientId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("PATIENT_NOT_FOUND", "No patient record was found"));
        recordLookup(patient, "RECEP_PATIENT_ID_LOOKUP");
        return PatientMapper.toResponse(patient);
    }

    @Transactional
    public PatientResponse byAadhaarNumber(String aadhaarNumber) {
        requireReceptionLookupPermission();
        String normalized = aadhaarNumber == null ? "" : aadhaarNumber.replaceAll("\\s+", "");
        if (!normalized.matches("\\d{12}")) throw new IllegalArgumentException("Aadhaar number must contain exactly 12 digits");
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        Patient patient = patients.findByOrganizationIdAndAadhaarNumber(organizationId, normalized)
                .filter(found -> branchId.equals(found.getBranchId()))
                .orElseThrow(() -> new ResourceNotFoundException("PATIENT_NOT_FOUND", "No patient record was found"));
        recordLookup(patient, "RECEP_PATIENT_AADHAAR_LOOKUP");
        return PatientMapper.toResponse(patient);
    }

    private void requireReceptionLookupPermission() {
        authorization.requirePermission("RECEP_PATIENT_VIEW");
        authorization.requirePermission("PATIENT_IDENTIFIER_VIEW");
    }

    private void recordLookup(Patient patient, String action) {
        audit.record(AuditService.AuditEntry.of("RECEPTIONIST", action, "Patient", patient.getId())
                .withSnapshot(null, Map.of("lookup", "performed")));
    }
}
