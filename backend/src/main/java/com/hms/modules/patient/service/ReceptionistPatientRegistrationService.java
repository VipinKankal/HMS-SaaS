package com.hms.modules.patient.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patient.dto.request.ReceptionistPatientRegistrationRequest;
import com.hms.modules.patient.dto.response.ReceptionistPatientRegistrationResponse;
import com.hms.modules.patient.entity.*;
import com.hms.modules.patient.repository.*;
import com.hms.modules.master.repository.GenderMasterRepository;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class ReceptionistPatientRegistrationService {
    private final PatientRepository patients; private final PatientContactRepository contacts; private final PatientIdentifierRepository identifiers;
    private final PatientFamilyRelationshipRepository relationships; private final NumberingService numbering; private final AuthorizationService auth; private final AuditService audit; private final GenderMasterRepository genders;
    public ReceptionistPatientRegistrationService(PatientRepository patients, PatientContactRepository contacts, PatientIdentifierRepository identifiers, PatientFamilyRelationshipRepository relationships, NumberingService numbering, AuthorizationService auth, AuditService audit, GenderMasterRepository genders) { this.patients=patients; this.contacts=contacts; this.identifiers=identifiers; this.relationships=relationships; this.numbering=numbering; this.auth=auth; this.audit=audit; this.genders=genders; }

    @Transactional
    public ReceptionistPatientRegistrationResponse register(ReceptionistPatientRegistrationRequest request) {
        auth.requirePermission("RECEP_PATIENT_CREATE"); UUID org=auth.requireOrganizationId(); Instant now=Instant.now();
        if (request.dateOfBirth() == null || request.dateOfBirth().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Date of birth must not be in the future");
        }
        if (request.genderId() == null || genders.findById(request.genderId()).filter(gender -> "ACTIVE".equals(gender.getStatus())).isEmpty()) {
            throw new ResourceNotFoundException("GENDER_NOT_FOUND", "Choose an active gender");
        }
        List<Map<String,Object>> duplicateCandidates = new ArrayList<>(); Set<UUID> duplicatePatientIds = new HashSet<>();
        boolean duplicateCheckPerformed = false;
        String mobile = normalizePhone(request.mobileNumber());
        if(mobile != null){
            Optional<PatientContact> existingMobile = contacts.findByOrganizationIdAndContactTypeAndContactValue(org, "MOBILE", mobile);
            if(existingMobile.isPresent()){
                Patient existingPatient = patients.findById(existingMobile.get().getPatientId()).orElse(null);
                if(existingPatient != null){
                    Map<String,Object> candidate = new LinkedHashMap<>();
                    candidate.put("patientId", existingPatient.getId());
                    candidate.put("uhid", existingPatient.getUhid());
                    candidate.put("name", existingPatient.getFirstName() + (existingPatient.getLastName()==null?"":" "+existingPatient.getLastName()));
                    candidate.put("matchField", "mobileNumber");
                    addCandidate(duplicateCandidates, duplicatePatientIds, candidate);
                }
            }
        }
        String aadhaar = blank(request.identityDocumentReference());
        if("AADHAAR".equalsIgnoreCase(request.identityDocumentType()) && aadhaar != null){
            Optional<PatientIdentifier> existingAadhaar = identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(org, "AADHAAR", aadhaar);
            if(existingAadhaar.isPresent()){
                Patient existingPatient = patients.findById(existingAadhaar.get().getPatientId()).orElse(null);
                if(existingPatient != null){
                    Map<String,Object> candidate = new LinkedHashMap<>();
                    candidate.put("patientId", existingPatient.getId());
                    candidate.put("uhid", existingPatient.getUhid());
                    candidate.put("name", existingPatient.getFirstName() + (existingPatient.getLastName()==null?"":" "+existingPatient.getLastName()));
                    candidate.put("matchField", "identityDocument");
                    addCandidate(duplicateCandidates, duplicatePatientIds, candidate);
                }
            }
        }
        String abha = blank(request.abhaNumber());
        if(abha != null){
            Optional<PatientIdentifier> existingAbha = identifiers.findByOrganizationIdAndIdentifierTypeAndIdentifierValue(org, "ABHA", abha);
            if(existingAbha.isPresent()){
                Patient existingPatient = patients.findById(existingAbha.get().getPatientId()).orElse(null);
                if(existingPatient != null){
                    Map<String,Object> candidate = new LinkedHashMap<>();
                    candidate.put("patientId", existingPatient.getId());
                    candidate.put("uhid", existingPatient.getUhid());
                    candidate.put("name", existingPatient.getFirstName() + (existingPatient.getLastName()==null?"":" "+existingPatient.getLastName()));
                    candidate.put("matchField", "abhaNumber");
                    addCandidate(duplicateCandidates, duplicatePatientIds, candidate);
                }
            }
        }
        String lastName = blank(request.lastName());
        if (request.dateOfBirth() != null && lastName != null) {
            for (Patient existingPatient : patients.findByOrganizationIdAndBranchIdAndFirstNameIgnoreCaseAndLastNameIgnoreCaseAndDateOfBirth(
                    org, auth.currentUser().branch().orElseThrow(), request.firstName().trim(), lastName, request.dateOfBirth())) {
                Map<String,Object> candidate = new LinkedHashMap<>();
                candidate.put("patientId", existingPatient.getId()); candidate.put("uhid", existingPatient.getUhid());
                candidate.put("name", existingPatient.getFirstName() + " " + existingPatient.getLastName()); candidate.put("matchField", "nameAndDateOfBirth");
                addCandidate(duplicateCandidates, duplicatePatientIds, candidate);
            }
        }
        duplicateCheckPerformed = true;

        Patient patient=new Patient(); patient.setOrganizationId(org); patient.setBranchId(auth.currentUser().branch().orElse(null)); patient.setRegisteredBy(auth.currentUserId()); patient.setUhid(numbering.next("PATIENT", org, null, "UHID"));
        patient.setFirstName(request.firstName().trim()); patient.setLastName(blank(request.lastName())); patient.setDateOfBirth(request.dateOfBirth()); patient.setEstimatedAgeYears(request.estimatedAgeYears()); patient.setGenderId(request.genderId()); patient.setAddressLine(blank(request.addressLine())); patient.setCity(blank(request.city())); patient.setState(blank(request.state())); patient.setPinCode(blank(request.pinCode())); patient.setEmergencyContactName(blank(request.emergencyContactName())); patient.setEmergencyContactNumber(normalizePhone(request.emergencyContactNumber())); patient.setEmergencyContactRelationship(blank(request.emergencyContactRelationship())); patient.setGuardianName(blank(request.guardianName())); patient.setRegistrationPath(request.registrationPath()); patient.setStatus("ACTIVE"); patient.setCreatedAt(now); patient.setUpdatedAt(now);
        patient=patients.save(patient); saveContact(patient.getId(), "MOBILE", request.mobileNumber(), true, now); saveContact(patient.getId(), "ALTERNATE_MOBILE", request.alternateMobile(), false, now); saveContact(patient.getId(), "EMAIL", request.emailAddress(), false, now);
        saveIdentifier(patient.getId(), request.identityDocumentType(), request.identityDocumentReference(), now); saveIdentifier(patient.getId(), "ABHA", request.abhaNumber(), now);
        String familyStatus="NOT_REQUESTED"; if(request.relatedPatientId()!=null){ Patient related=patients.findById(request.relatedPatientId()).filter(p->org.equals(p.getOrganizationId())).orElseThrow(()->new ResourceNotFoundException("PATIENT_NOT_FOUND","Related patient not found")); if(patient.getId().equals(related.getId())) throw new IllegalArgumentException("A patient cannot be linked to themself"); if(relationships.existsByOrganizationIdAndPatientIdAndRelatedPatientIdAndRelationshipType(org,patient.getId(),related.getId(),request.relationshipType())) throw new IllegalStateException("Family relationship already exists"); PatientFamilyRelationship relation=new PatientFamilyRelationship(); relation.setOrganizationId(org);relation.setPatientId(patient.getId());relation.setRelatedPatientId(related.getId());relation.setRelationshipType(request.relationshipType());relation.setVerificationStatus("CONFIRMED");relation.setCreatedBy(auth.currentUserId());relation.setCreatedAt(now);relation.setUpdatedAt(now);relationships.save(relation);familyStatus="CONFIRMED"; }
        audit.record(AuditService.AuditEntry.of("PATIENT","RECEP_PATIENT_REGISTER","Patient",patient.getId()).withPatient(patient.getId()).withSnapshot(null, java.util.Map.of("registrationPath",request.registrationPath(),"familyLinkStatus",familyStatus)));
        return new ReceptionistPatientRegistrationResponse(patient.getId(), patient.getFirstName()+(patient.getLastName()==null?"":" "+patient.getLastName()), patient.getUhid(), patient.getCreatedAt(), patient.getBranchId(), familyStatus, duplicateCandidates, duplicateCheckPerformed);
    }
    private void saveContact(UUID patientId,String type,String value,boolean primary,Instant now){ value=type.contains("MOBILE")?normalizePhone(value):blank(value); if(value==null)return; PatientContact c=new PatientContact();c.setPatientId(patientId);c.setContactType(type);c.setContactValue(value);c.setIsPrimary(primary);c.setVerified(false);c.setCreatedAt(now);c.setUpdatedAt(now);contacts.save(c); }
    private static void addCandidate(List<Map<String,Object>> candidates, Set<UUID> patientIds, Map<String,Object> candidate) { if (patientIds.add((UUID) candidate.get("patientId"))) candidates.add(candidate); }
    private void saveIdentifier(UUID patientId,String type,String value,Instant now){ if(blank(type)==null||blank(value)==null)return; PatientIdentifier i=new PatientIdentifier();i.setPatientId(patientId);i.setIdentifierType(type.trim().toUpperCase(Locale.ROOT));i.setIdentifierValue(value.trim());i.setIsPrimary(false);i.setCreatedAt(now);i.setUpdatedAt(now);identifiers.save(i); }
    private static String normalizePhone(String v){ if(v==null)return null; String n=v.replaceAll("[^0-9+]",""); return n.isBlank()?null:n; } private static String blank(String v){ return v==null||v.isBlank()?null:v.trim(); }
}
