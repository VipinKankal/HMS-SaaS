package com.hms.modules.doctor.mapper;

import com.hms.modules.doctor.dto.request.DoctorLeaveRequest;
import com.hms.modules.doctor.dto.response.DoctorLeaveResponse;
import com.hms.modules.doctor.entity.DoctorLeave;
public final class DoctorLeaveMapper {

    private DoctorLeaveMapper() {
    }

    public static DoctorLeaveResponse toResponse(DoctorLeave entity) {
        return new DoctorLeaveResponse(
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

    public static void apply(DoctorLeave entity, DoctorLeaveRequest request) {
        entity.setBranchId(request.branchId());
        entity.setStartAt(request.startAt());
        entity.setEndAt(request.endAt());
        entity.setReason(request.reason());
        entity.setStatus(request.status());
    }
}
