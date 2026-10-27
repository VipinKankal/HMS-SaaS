package com.hms.modules.patient.service;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.*;
import com.hms.security.AuthorizationService;
import com.hms.modules.patient.dto.request.PatientFamilyRelationshipRequest;
import com.hms.modules.patient.dto.response.PatientFamilyRelationshipResponse;
import com.hms.modules.patient.entity.*;
import com.hms.modules.patient.repository.*;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class PatientFamilyRelationshipService {
 private final PatientFamilyRelationshipRepository links; private final PatientRepository patients; private final AuthorizationService auth; private final AuditService audit;
 public PatientFamilyRelationshipService(PatientFamilyRelationshipRepository l, PatientRepository p, AuthorizationService a, AuditService u){links=l;patients=p;auth=a;audit=u;}
 @Transactional(readOnly=true) public List<PatientFamilyRelationshipResponse> list(UUID patientId){ UUID org=auth.requireOrganizationId(); requirePatient(patientId,org); return links.findByOrganizationIdAndPatientIdOrOrganizationIdAndRelatedPatientId(org,patientId,org,patientId).stream().map(this::response).toList(); }
 @Transactional public PatientFamilyRelationshipResponse create(UUID patientId, PatientFamilyRelationshipRequest request){ UUID org=auth.requireOrganizationId(); requirePatient(patientId,org); requirePatient(request.relatedPatientId(),org); if(patientId.equals(request.relatedPatientId())) throw new BusinessValidationException("PATIENT_FAMILY_SELF_LINK", "A patient cannot be linked to themself"); if(links.existsByOrganizationIdAndPatientIdAndRelatedPatientIdAndRelationshipType(org,patientId,request.relatedPatientId(),request.relationshipType())) throw new ConflictException("PATIENT_FAMILY_DUPLICATE", "This family relationship already exists"); PatientFamilyRelationship e=new PatientFamilyRelationship(); e.setOrganizationId(org);e.setPatientId(patientId);e.setRelatedPatientId(request.relatedPatientId());e.setRelationshipType(request.relationshipType());e.setVerificationStatus("CONFIRMED");e.setCreatedBy(auth.currentUserId());e.setCreatedAt(Instant.now());e.setUpdatedAt(Instant.now());e=links.save(e);audit.record(AuditService.AuditEntry.of("PATIENT","PATIENT_FAMILY_LINK_CREATE","PatientFamilyRelationship",e.getId()).withPatient(patientId));return response(e); }
 @Transactional public void remove(UUID patientId, UUID id){ UUID org=auth.requireOrganizationId(); requirePatient(patientId,org); PatientFamilyRelationship e=links.findByIdAndOrganizationId(id,org).orElseThrow(()->new ResourceNotFoundException("PATIENT_FAMILY_LINK_NOT_FOUND","Family relationship not found")); if(!patientId.equals(e.getPatientId())&&!patientId.equals(e.getRelatedPatientId())) throw new ResourceNotFoundException("PATIENT_FAMILY_LINK_NOT_FOUND","Family relationship not found");links.delete(e);audit.record(AuditService.AuditEntry.of("PATIENT","PATIENT_FAMILY_LINK_REMOVE","PatientFamilyRelationship",id).withPatient(patientId)); }
 private void requirePatient(UUID id,UUID org){Patient p=patients.findById(id).orElseThrow(()->new ResourceNotFoundException("PATIENT_NOT_FOUND","Patient not found"));if(!org.equals(p.getOrganizationId()) || (auth.hasRole("RECEPTIONIST") && !auth.requireBranchId().equals(p.getBranchId())))throw new ResourceNotFoundException("PATIENT_NOT_FOUND","Patient not found");}
 private PatientFamilyRelationshipResponse response(PatientFamilyRelationship e){return new PatientFamilyRelationshipResponse(e.getId(),e.getPatientId(),e.getRelatedPatientId(),e.getRelationshipType(),e.getVerificationStatus(),e.getCreatedAt());}
}
