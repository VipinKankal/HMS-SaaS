package com.hms.doctor;

final class DoctorScheduleMapper {

    private DoctorScheduleMapper() {
    }

    static DoctorScheduleResponse toResponse(DoctorSchedule entity) {
        return new DoctorScheduleResponse(
                entity.getId(),
                entity.getDoctorId(),
                entity.getBranchId(),
                entity.getDepartmentId(),
                entity.getDayOfWeek(),
                entity.getStartTime(),
                entity.getEndTime(),
                entity.getSlotDurationMinutes(),
                entity.getEffectiveFrom(),
                entity.getEffectiveTo(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(DoctorSchedule entity, DoctorScheduleRequest request) {
        entity.setBranchId(request.branchId());
        entity.setDepartmentId(request.departmentId());
        entity.setDayOfWeek(request.dayOfWeek());
        entity.setStartTime(request.startTime());
        entity.setEndTime(request.endTime());
        entity.setSlotDurationMinutes(request.slotDurationMinutes());
        entity.setEffectiveFrom(request.effectiveFrom());
        entity.setEffectiveTo(request.effectiveTo());
        entity.setStatus(request.status());
    }
}
