package com.hms.receptionist.repository;

import com.hms.receptionist.entity.DoctorAdmissionAdvice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DoctorAdmissionAdviceRepository extends JpaRepository<DoctorAdmissionAdvice, UUID> {

    List<DoctorAdmissionAdvice> findByOrganizationIdAndBranchIdAndPatientIdAndStatus(
            UUID organizationId, UUID branchId, UUID patientId, String status);

    Optional<DoctorAdmissionAdvice> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from DoctorAdmissionAdvice a where a.id = :id and a.organizationId = :organizationId")
    Optional<DoctorAdmissionAdvice> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}
