package com.hms.modules.receptionist.service;

import com.hms.common.response.PageResponse;
import com.hms.modules.patient.dto.response.PatientResponse;
import com.hms.modules.patient.repository.PatientContactRepository;
import com.hms.modules.patient.service.PatientService;
import com.hms.modules.receptionist.dto.response.ReceptionistPatientDirectoryRow;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ReceptionistPatientDirectoryService {
    private final PatientService patientService;
    private final PatientContactRepository contacts;
    private final AuthorizationService authorization;

    public ReceptionistPatientDirectoryService(PatientService patientService,
                                               PatientContactRepository contacts,
                                               AuthorizationService authorization) {
        this.patientService = patientService;
        this.contacts = contacts;
        this.authorization = authorization;
    }

    @Transactional(readOnly = true)
    public PageResponse<ReceptionistPatientDirectoryRow> list(String query, String status, int page, int size) {
        authorization.requirePermission("RECEP_PATIENT_VIEW");
        PageResponse<PatientResponse> patients = patientService.list(query, null, status, null, null, page, size);
        List<UUID> ids = patients.content().stream().map(patient -> patient.id()).toList();
        Map<UUID, String> mobileByPatient = new LinkedHashMap<>();
        if (!ids.isEmpty()) {
            contacts.findMobileContactsForPatients(ids).forEach(contact ->
                    mobileByPatient.putIfAbsent(contact.getPatientId(), contact.getContactValue()));
        }
        List<ReceptionistPatientDirectoryRow> rows = patients.content().stream()
                .map(patient -> toRow(patient, mobileByPatient))
                .toList();
        return PageResponse.of(rows, patients.page(), patients.size(), patients.totalElements(), patients.totalPages());
    }

    private ReceptionistPatientDirectoryRow toRow(PatientResponse patient, Map<UUID, String> mobileByPatient) {
        return new ReceptionistPatientDirectoryRow(patient.id(), patient.uhid(), patient.firstName(),
                patient.middleName(), patient.lastName(), patient.dateOfBirth(), patient.genderId(),
                mobileByPatient.get(patient.id()), patient.status());
    }
}
