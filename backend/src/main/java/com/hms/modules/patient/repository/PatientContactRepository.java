package com.hms.modules.patient.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;
import java.util.Collection;
import java.util.List;

import com.hms.modules.patient.entity.PatientContact;
public interface PatientContactRepository extends JpaRepository<PatientContact, UUID> {

    @Query("""
            select c from PatientContact c
            where c.patientId in :patientIds and c.contactType = 'MOBILE'
            order by case when c.isPrimary = true then 0 else 1 end, c.createdAt asc
            """)
    List<PatientContact> findMobileContactsForPatients(@Param("patientIds") Collection<UUID> patientIds);

    Page<PatientContact> findByPatientId(UUID patientId, Pageable pageable);

    Optional<PatientContact> findByIdAndPatientId(UUID id, UUID patientId);

    @Query("""
            select c from PatientContact c
            join c.patient p
            where p.organizationId = :organizationId
              and c.contactType = :contactType
              and c.contactValue = :contactValue
            """)
    Optional<PatientContact> findByOrganizationIdAndContactTypeAndContactValue(
            @Param("organizationId") UUID organizationId,
            @Param("contactType") String contactType,
            @Param("contactValue") String contactValue);
}
