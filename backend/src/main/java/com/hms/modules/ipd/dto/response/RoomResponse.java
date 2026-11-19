package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record RoomResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID wardId,
        String roomNumber,
        String serviceCode,
        String roomType,
        String status,
        Instant createdAt,
        String roomName,
        String location,
        Integer capacity,
        String eligibility,
        String facilities,
        String notes,
        Instant updatedAt,
        long actualBedCount,
        long availableBedCount,
        long occupiedBedCount,
        long reservedBedCount,
        long maintenanceBedCount
) {
    public RoomResponse withBedCounts(long actual, long available, long occupied, long reserved, long maintenance) {
        return new RoomResponse(id, organizationId, branchId, wardId, roomNumber, serviceCode, roomType, status,
                createdAt, roomName, location, capacity, eligibility, facilities, notes, updatedAt,
                actual, available, occupied, reserved, maintenance);
    }
}
