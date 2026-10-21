package com.hms.modules.patientportal.repository;


import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.patientportal.entity.PatientPortalAccount;
public interface PatientPortalAccountRepository extends JpaRepository<PatientPortalAccount, UUID> {

    @org.springframework.data.jpa.repository.Query("select count(p) > 0 from Patient p where p.id = :patientId and p.organizationId = :organizationId")
    boolean patientBelongsToOrganization(
            @org.springframework.data.repository.query.Param("patientId") UUID patientId,
            @org.springframework.data.repository.query.Param("organizationId") UUID organizationId);

    Optional<PatientPortalAccount> findByPatientId(UUID patientId);

    Optional<PatientPortalAccount> findByEmailIgnoreCase(String email);

    Optional<PatientPortalAccount> findByPhone(String phone);
}
