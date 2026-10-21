package com.hms.modules.receptionist.repository;

import com.hms.modules.receptionist.entity.ShiftHandover;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShiftHandoverRepository extends JpaRepository<ShiftHandover, UUID> {

    List<ShiftHandover> findByOrganizationIdAndBranchIdAndShiftDate(UUID organizationId, UUID branchId, LocalDate shiftDate);

    Optional<ShiftHandover> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
