package com.hms.ipd;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RoomRepository extends JpaRepository<Room, UUID> {

    Page<Room> findByWardId(UUID wardId, Pageable pageable);

    Page<Room> findByWardIdAndStatus(UUID wardId, String status, Pageable pageable);

    Page<Room> findByStatus(String status, Pageable pageable);

    boolean existsByWardIdAndRoomNumberIgnoreCase(UUID wardId, String roomNumber);

    boolean existsByWardIdAndRoomNumberIgnoreCaseAndIdNot(UUID wardId, String roomNumber, UUID id);
}
