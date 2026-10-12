package com.hms.appointment;

final class AppointmentTypeMapper {

    private AppointmentTypeMapper() {
    }

    static AppointmentTypeResponse toResponse(AppointmentType entity) {
        return new AppointmentTypeResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getName(),
                entity.getCode(),
                entity.getDurationMinutes(),
                entity.getDefaultFee(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(AppointmentType entity, AppointmentTypeRequest request) {
        entity.setBranchId(request.branchId());
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setDurationMinutes(request.durationMinutes());
        entity.setDefaultFee(request.defaultFee());
        entity.setStatus(request.status());
    }
}
