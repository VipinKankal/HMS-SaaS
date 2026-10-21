package com.hms.modules.organization.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.UUID;

import com.hms.modules.organization.entity.Holiday;
public interface HolidayRepository extends JpaRepository<Holiday, UUID> {

    @org.springframework.data.jpa.repository.Query("select h from Holiday h where h.organizationId = :organizationId and (h.branchId is null or h.branchId = :branchId) and (:start is null or h.holidayDate >= :start) and (:end is null or h.holidayDate <= :end)")
    Page<Holiday> search(UUID organizationId, UUID branchId, LocalDate start, LocalDate end, Pageable pageable);

    Page<Holiday> findByOrganizationId(UUID organizationId, Pageable pageable);

    Page<Holiday> findByHolidayDateBetween(LocalDate startDate, LocalDate endDate, Pageable pageable);

    Page<Holiday> findByOrganizationIdAndHolidayDateBetween(
            UUID organizationId, LocalDate startDate, LocalDate endDate, Pageable pageable);
}
