package com.hms.doctor;

final class DoctorFeeMapper {

    private DoctorFeeMapper() {
    }

    static DoctorFeeResponse toResponse(DoctorFee entity) {
        return new DoctorFeeResponse(
                entity.getId(),
                entity.getDoctorId(),
                entity.getBranchId(),
                entity.getAppointmentTypeId(),
                entity.getFee(),
                entity.getCurrencyCode(),
                entity.getEffectiveFrom(),
                entity.getEffectiveTo(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(DoctorFee entity, DoctorFeeRequest request) {
        entity.setBranchId(request.branchId());
        entity.setAppointmentTypeId(request.appointmentTypeId());
        entity.setFee(request.fee());
        entity.setCurrencyCode(request.currencyCode());
        entity.setEffectiveFrom(request.effectiveFrom());
        entity.setEffectiveTo(request.effectiveTo());
        entity.setStatus(request.status());
    }
}
