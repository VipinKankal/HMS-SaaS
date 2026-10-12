package com.hms.doctor;

final class DoctorBlockedSlotMapper {

    private DoctorBlockedSlotMapper() {
    }

    static DoctorBlockedSlotResponse toResponse(DoctorBlockedSlot entity) {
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

    static void apply(DoctorBlockedSlot entity, DoctorBlockedSlotRequest request) {
        entity.setBranchId(request.branchId());
        entity.setStartAt(request.startAt());
        entity.setEndAt(request.endAt());
        entity.setReason(request.reason());
        entity.setStatus(request.status());
    }
}
