package com.hms.modules.ipd.mapper;

import com.hms.modules.ipd.dto.response.BedAssignmentResponse;
import com.hms.modules.ipd.entity.BedAssignment;
public final class BedAssignmentMapper {

    private BedAssignmentMapper() { }

    public static BedAssignmentResponse toResponse(BedAssignment entity) {
        return new BedAssignmentResponse(
                entity.getId(),
                entity.getAdmissionId(),
                entity.getBedId(),
                entity.getAssignedAt(),
                entity.getReleasedAt(),
                entity.getStatus(),
                entity.getAssignedBy(),
                entity.getReleaseReason(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getIpdDailyTariff(),
                entity.getIpdCurrencyCode());
    }
}
