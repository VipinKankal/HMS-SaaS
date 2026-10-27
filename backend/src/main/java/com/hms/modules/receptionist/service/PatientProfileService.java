package com.hms.modules.receptionist.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.document.entity.Document;
import com.hms.modules.document.repository.DocumentRepository;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.entity.PatientIdentifier;
import com.hms.modules.patient.entity.PatientContact;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.patient.repository.PatientIdentifierRepository;
import com.hms.modules.patient.repository.PatientContactRepository;
import com.hms.modules.receptionist.dto.response.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.hms.modules.patient.service.PatientAge;

@Service
public class PatientProfileService {

    private final PatientRepository patientRepository;
    private final PatientIdentifierRepository identifierRepository;
    private final PatientContactRepository contactRepository;
    private final OpdVisitRepository opdVisitRepository;
    private final AdmissionRepository admissionRepository;
    private final DocumentRepository documentRepository;
    private final AuthorizationService authorizationService;

    public PatientProfileService(PatientRepository patientRepository,
                                 PatientIdentifierRepository identifierRepository,
                                 PatientContactRepository contactRepository,
                                 OpdVisitRepository opdVisitRepository,
                                 AdmissionRepository admissionRepository,
                                 DocumentRepository documentRepository,
                                 AuthorizationService authorizationService) {
        this.patientRepository = patientRepository;
        this.identifierRepository = identifierRepository;
        this.contactRepository = contactRepository;
        this.opdVisitRepository = opdVisitRepository;
        this.admissionRepository = admissionRepository;
        this.documentRepository = documentRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public PatientProfileResponse getProfile(UUID patientId) {
        authorizationService.requirePermission("RECEP_PATIENT_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found"));
        authorizationService.requireOrganizationMatch(patient.getOrganizationId());
        if (!branchId.equals(patient.getBranchId())) {
            throw new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found");
        }

        PatientProfileResponse dto = new PatientProfileResponse();
        dto.setPatientId(patient.getId());
        dto.setUhid(patient.getUhid());
        dto.setFirstName(patient.getFirstName());
        dto.setMiddleName(patient.getMiddleName());
        dto.setLastName(patient.getLastName());
        dto.setDisplayName(patient.getFirstName() + " " + (patient.getMiddleName() != null ? patient.getMiddleName() + " " : "") + patient.getLastName());
        dto.setDateOfBirth(patient.getDateOfBirth() != null ? patient.getDateOfBirth().toString() : null);
        if (patient.getDateOfBirth() != null) {
            dto.setAge(PatientAge.completedYears(patient.getDateOfBirth(), LocalDate.now()));
        }
        dto.setMaritalStatus(patient.getMaritalStatus());
        dto.setStatus(patient.getStatus());

        var contacts = contactRepository.findByPatientId(patientId, PageRequest.of(0, 50));
        for (PatientContact c : contacts.getContent()) {
            if ("MOBILE".equals(c.getContactType()) && Boolean.TRUE.equals(c.getIsPrimary())) {
                dto.setMobile(c.getContactValue());
            } else if ("EMAIL".equals(c.getContactType()) && Boolean.TRUE.equals(c.getIsPrimary())) {
                dto.setEmail(c.getContactValue());
            }
        }

        List<String> identityTypes = new ArrayList<>();
        var identifiers = identifierRepository.findByPatientId(patientId, PageRequest.of(0, 50));
        for (PatientIdentifier id : identifiers.getContent()) {
            identityTypes.add(id.getIdentifierType());
        }
        dto.setIdentityTypes(identityTypes);

        List<VisitSummary> visits = new ArrayList<>();
        var visitPage = opdVisitRepository.findByPatientIdAndOrganizationIdAndBranchId(
                patientId, orgId, branchId, PageRequest.of(0, 20));
        for (OpdVisit visit : visitPage.getContent()) {
            VisitSummary vs = new VisitSummary();
            vs.setVisitId(visit.getId());
            vs.setVisitNumber(visit.getVisitNumber());
            vs.setVisitDate(visit.getCreatedAt() != null ? visit.getCreatedAt().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime() : null);
            vs.setVisitType(visit.getVisitTypeId() != null ? visit.getVisitTypeId().toString() : null);
            vs.setStatus(visit.getStatus());
            visits.add(vs);
        }
        dto.setVisits(visits);

        List<AdmissionSummary> admissions = new ArrayList<>();
        var admissionPage = admissionRepository.searchByOrgAndBranch(
                orgId, branchId, null, patientId, null, PageRequest.of(0, 20));
        for (Admission adm : admissionPage.getContent()) {
            AdmissionSummary as = new AdmissionSummary();
            as.setAdmissionId(adm.getId());
            as.setAdmittedAt(adm.getAdmittedAt() != null ? adm.getAdmittedAt().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime() : null);
            as.setDischargedAt(adm.getDischargeAt() != null ? adm.getDischargeAt().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime() : null);
            as.setAdmissionNumber(adm.getAdmissionNumber());
            as.setStatus(adm.getStatus());
            admissions.add(as);
        }
        dto.setAdmissions(admissions);

        List<DocumentSummary> documents = new ArrayList<>();
        var docList = documentRepository.findByPatientIdAndOrganizationIdAndBranchIdOrderByCreatedAtDesc(patientId, orgId, branchId);
        for (Document doc : docList) {
            DocumentSummary ds = new DocumentSummary();
            ds.setDocumentId(doc.getId());
            ds.setDocumentType(doc.getDocumentTypeId() != null ? doc.getDocumentTypeId().toString() : null);
            ds.setFileName(doc.getFileName());
            ds.setMimeType(doc.getMimeType());
            ds.setFileSize(doc.getFileSize());
            ds.setUploadedAt(doc.getCreatedAt() != null ? doc.getCreatedAt().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime() : null);
            documents.add(ds);
        }
        dto.setDocuments(documents);

        return dto;
    }
}
