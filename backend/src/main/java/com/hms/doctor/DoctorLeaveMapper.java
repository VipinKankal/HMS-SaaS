package com.hms.doctor;

final class DoctorLeaveMapper {

    private DoctorLeaveMapper() {
    }

    static DoctorLeaveResponse toResponse(DoctorLeave entity) {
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

    static void apply(DoctorLeave entity, DoctorLeaveRequest request) {
        entity.setBranchId(request.branchId());
        entity.setStartAt(request.startAt());
        entity.setEndAt(request.endAt());
        entity.setReason(request.reason());
        entity.setStatus(request.status());
    }
}
