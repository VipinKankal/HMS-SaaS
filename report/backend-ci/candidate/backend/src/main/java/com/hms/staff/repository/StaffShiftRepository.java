package com.hms.modules.staff.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.hms.modules.staff.entity.StaffShift;

public interface StaffShiftRepository extends JpaRepository<StaffShift, UUID> {

    List<StaffShift> findByBranchIdAndShiftDateBetweenOrderByShiftDateAsc(
            UUID branchId, LocalDate from, LocalDate to);

    List<StaffShift> findByUserIdAndShiftDateBetweenOrderByShiftDateAsc(
            UUID userId, LocalDate from, LocalDate to);

    @Query("select s from StaffShift s where s.userId = :userId and s.status = 'SCHEDULED' "
            + "and s.startAt < :end and s.endAt > :start")
    List<StaffShift> findOverlappingForUser(@Param("userId") UUID userId,
                                            @Param("start") Instant start,
                                            @Param("end") Instant end);

    long countByBranchIdInAndStatus(Collection<UUID> branchIds, String status);

    @Query("select s.shiftDefinitionId, count(s) from StaffShift s "
            + "where s.branchId in :branchIds and s.status = 'SCHEDULED' "
            + "group by s.shiftDefinitionId order by count(s) desc")
    List<Object[]> countByShiftDefinitionForBranches(@Param("branchIds") Collection<UUID> branchIds);
}
