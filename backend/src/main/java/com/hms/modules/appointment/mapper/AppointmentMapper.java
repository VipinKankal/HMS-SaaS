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
                entity.getNotes(),
                entity.getBookedBy(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                null, null, null, null, null, null, null, null, null, null, null,
                entity.getConsultationFeeVersionId(), entity.getConsultationFeeType(), entity.getConsultationFee(),
                entity.getConsultationCurrency(), entity.getFollowUpValidityDaysSnapshot(),
                entity.getFollowUpEligibleUntil(), true, entity.getBookedAt(),
                entity.getConsultationMode(), entity.getReason());
    }

    public static AppointmentResponse withDisplay(Appointment entity, java.util.Map<String, Object> display) {
        AppointmentResponse base = toResponse(entity);
        return new AppointmentResponse(base.id(), base.organizationId(), base.branchId(), base.patientId(), base.doctorId(),
                base.departmentId(), base.appointmentTypeId(), base.appointmentNumber(), base.scheduledStartAt(),
                base.scheduledEndAt(), base.status(), base.notes(), base.bookedBy(), base.createdAt(),
                base.updatedAt(), text(display, "patient_name"), text(display, "patient_mrn"),
                integer(display, "patient_age"), text(display, "patient_gender"), text(display, "doctor_name"),
                text(display, "department_name"), text(display, "appointment_type_name"),
                entity.getConsultationFee(), null, text(display, "opd_token"), text(display, "queue_status"),
                entity.getConsultationFeeVersionId(), entity.getConsultationFeeType(), entity.getConsultationFee(),
                entity.getConsultationCurrency(), entity.getFollowUpValidityDaysSnapshot(),
                entity.getFollowUpEligibleUntil(), true, base.bookedAt(),
                base.consultationMode(), base.reason());
    }

    private static Integer integer(java.util.Map<String, Object> values, String key) {
        Object value = values.get(key);
        return value instanceof Number ? ((Number) value).intValue() : null;
    }

    private static String text(java.util.Map<String, Object> values, String key) {
        Object value = values.get(key);
        return value == null ? null : value.toString();
    }

    public static void apply(Appointment entity, AppointmentRequest request) {
        entity.setPatientId(request.patientId());
        entity.setDoctorId(request.doctorId());
        entity.setDepartmentId(request.departmentId());
        entity.setAppointmentTypeId(request.appointmentTypeId());
        entity.setScheduledStartAt(request.scheduledStartAt());
        entity.setScheduledEndAt(request.scheduledEndAt());
        if (request.reason() != null) {
            entity.setReason(request.reason());
        }
        if (request.consultationMode() != null) {
            entity.setConsultationMode(request.consultationMode());
        }
        entity.setNotes(request.notes());
    }
}
