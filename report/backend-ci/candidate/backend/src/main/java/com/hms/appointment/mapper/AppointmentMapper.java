package com.hms.modules.appointment.mapper;

import com.hms.modules.appointment.dto.request.AppointmentRequest;
import com.hms.modules.appointment.dto.response.AppointmentResponse;
import com.hms.modules.appointment.entity.Appointment;
public final class AppointmentMapper {

    private AppointmentMapper() {
    }

    public static AppointmentResponse toResponse(Appointment entity) {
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

    public static void apply(Appointment entity, AppointmentRequest request) {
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
