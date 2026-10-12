package com.hms.appointment;

final class AppointmentMapper {

    private AppointmentMapper() {
    }

    static AppointmentResponse toResponse(Appointment entity) {
        return new AppointmentResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getPatientId(),
                entity.getDoctorId(),
                entity.getDepartmentId(),
                entity.getAppointmentTypeId(),
                entity.getAppointmentNumber(),
                entity.getScheduledStartAt(),
                entity.getScheduledEndAt(),
                entity.getStatus(),
                entity.getReason(),
                entity.getNotes(),
                entity.getBookedBy(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(Appointment entity, AppointmentRequest request) {
        entity.setPatientId(request.patientId());
        entity.setDoctorId(request.doctorId());
        entity.setDepartmentId(request.departmentId());
        entity.setAppointmentTypeId(request.appointmentTypeId());
        entity.setScheduledStartAt(request.scheduledStartAt());
        entity.setScheduledEndAt(request.scheduledEndAt());
        entity.setReason(request.reason());
        entity.setNotes(request.notes());
    }
}
