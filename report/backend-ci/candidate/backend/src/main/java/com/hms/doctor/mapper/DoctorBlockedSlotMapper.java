package com.hms.modules.doctor.mapper;

import com.hms.modules.doctor.dto.request.DoctorBlockedSlotRequest;
import com.hms.modules.doctor.dto.response.DoctorBlockedSlotResponse;
import com.hms.modules.doctor.entity.DoctorBlockedSlot;
public final class DoctorBlockedSlotMapper {

    private DoctorBlockedSlotMapper() {
    }

    public static DoctorBlockedSlotResponse toResponse(DoctorBlockedSlot entity) {
        return new DoctorBlockedSlotResponse(
                entity.getId(),
                entity.getDoctorId(),
                entity.getBranchId(),
                entity.getStartAt(),
                entity.getEndAt(),
                entity.getReason(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(DoctorBlockedSlot entity, DoctorBlockedSlotRequest request) {
        entity.setBranchId(request.branchId());
        entity.setStartAt(request.startAt());
        entity.setEndAt(request.endAt());
        entity.setReason(request.reason());
        entity.setStatus(request.status());
    }
}
