package com.hms.ipd;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface BedRepository extends JpaRepository<Bed, UUID> {

    Page<Bed> findByRoomId(UUID roomId, Pageable pageable);

    Page<Bed> findByRoomIdAndStatus(UUID roomId, String status, Pageable pageable);

    Page<Bed> findByWardId(UUID wardId, Pageable pageable);

    Page<Bed> findByWardIdAndStatus(UUID wardId, String status, Pageable pageable);

    Page<Bed> findByStatus(String status, Pageable pageable);

    boolean existsByRoomIdAndBedNumberIgnoreCase(UUID roomId, String bedNumber);

    boolean existsByRoomIdAndBedNumberIgnoreCaseAndIdNot(UUID roomId, String bedNumber, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bed b where b.id = :id")
    Optional<Bed> findForUpdate(@Param("id") UUID id);
}
