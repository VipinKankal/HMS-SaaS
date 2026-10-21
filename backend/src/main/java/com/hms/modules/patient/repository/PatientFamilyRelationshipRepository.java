package com.hms.modules.patient.repository;
import com.hms.modules.patient.entity.PatientFamilyRelationship;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface PatientFamilyRelationshipRepository extends JpaRepository<PatientFamilyRelationship, UUID> {
    List<PatientFamilyRelationship> findByOrganizationIdAndPatientIdOrOrganizationIdAndRelatedPatientId(UUID orgA, UUID patientId, UUID orgB, UUID relatedPatientId);
    boolean existsByOrganizationIdAndPatientIdAndRelatedPatientIdAndRelationshipType(UUID org, UUID patient, UUID related, String type);
    Optional<PatientFamilyRelationship> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
