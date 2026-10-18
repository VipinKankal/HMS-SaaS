package com.hms.receptionist.repository;

import com.hms.receptionist.entity.AttendantPass;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AttendantPassRepository extends JpaRepository<AttendantPass, UUID> {

    Page<AttendantPass> findByOrganizationIdAndBranchId(UUID organizationId, UUID branchId, Pageable pageable);

    Page<AttendantPass> findByAdmissionId(UUID admissionId, Pageable pageable);

    Optional<AttendantPass> findByOrganizationIdAndPassNumber(UUID organizationId, String passNumber);

    Optional<AttendantPass> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
