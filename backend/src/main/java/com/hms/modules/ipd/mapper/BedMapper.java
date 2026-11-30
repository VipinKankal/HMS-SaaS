package com.hms.modules.ipd.mapper;

import com.hms.modules.ipd.dto.request.BedRequest;
import com.hms.modules.ipd.dto.response.BedResponse;
import com.hms.modules.ipd.entity.Bed;
import com.hms.common.catalog.MasterRecordStatus;
public final class BedMapper {

    private BedMapper() { }

    public static BedResponse toResponse(Bed entity) {
        return new BedResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getWardId(),
                entity.getRoomId(),
                entity.getBedNumber(),
                entity.getServiceCode(),
                entity.getBedType(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(), entity.getActive(), entity.getEligibility(),
                entity.getEquipment() == null || entity.getEquipment().isBlank() ? java.util.Set.of()
                    : java.util.Set.copyOf(java.util.Arrays.asList(entity.getEquipment().split(","))),
                entity.getNotes(), null, null,
                MasterRecordStatus.effective(entity.getActive() ? "ACTIVE" : "INACTIVE", entity.getDeletedAt()));
    }

    public static void apply(Bed entity, BedRequest request) {
        entity.setRoomId(request.roomId());
        entity.setWardId(request.wardId());
        entity.setBedNumber(request.bedNumber());
        entity.setBedType(request.bedType());
        // Occupancy status is managed by the service/lifecycle, not metadata mapping.
        entity.setEligibility(request.eligibility() == null ? "ANY" : request.eligibility());
        entity.setEquipment(String.join(",", request.equipment() == null ? java.util.Set.of() : request.equipment()));
        entity.setNotes(request.notes());
        if (request.active() != null) entity.setActive(request.active());
    }
}
