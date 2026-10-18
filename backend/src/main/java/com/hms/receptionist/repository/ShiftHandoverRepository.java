package com.hms.receptionist.repository;

import com.hms.receptionist.entity.ShiftHandover;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ShiftHandoverRepository extends JpaRepository<ShiftHandover, UUID> {

    List<ShiftHandover> findByOrganizationIdAndBranchIdAndShiftDate(UUID organizationId, UUID branchId, LocalDate shiftDate);

    Optional<ShiftHandover> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
