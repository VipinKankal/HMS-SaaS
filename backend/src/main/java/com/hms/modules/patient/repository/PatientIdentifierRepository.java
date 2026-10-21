package com.hms.modules.patient.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.patient.entity.PatientIdentifier;
public interface PatientIdentifierRepository extends JpaRepository<PatientIdentifier, UUID> {

    Page<PatientIdentifier> findByPatientId(UUID patientId, Pageable pageable);

    Optional<PatientIdentifier> findByIdAndPatientId(UUID id, UUID patientId);

    @Query("""
            select i from PatientIdentifier i
            join i.patient p
            where p.organizationId = :organizationId
              and i.identifierType = :identifierType
              and i.identifierValue = :identifierValue
            """)
    Optional<PatientIdentifier> findByOrganizationIdAndIdentifierTypeAndIdentifierValue(
            @Param("organizationId") UUID organizationId,
            @Param("identifierType") String identifierType,
            @Param("identifierValue") String identifierValue);
}
