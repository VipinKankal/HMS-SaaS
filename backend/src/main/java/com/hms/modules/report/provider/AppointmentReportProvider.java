package com.hms.modules.report.provider;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.appointment.entity.Appointment;
import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.modules.report.dto.request.ReportFilters;
import com.hms.modules.report.service.ReportDataProvider;
/**
 * Branch-scoped appointment register. Reuses the appointment module's tenant-scoped search.
 */
@Component
public class AppointmentReportProvider implements ReportDataProvider {

    private final AppointmentRepository appointmentRepository;

    public AppointmentReportProvider(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    @Override
    public Page<Map<String, Object>> search(UUID organizationId,
                                            UUID branchId,
                                            Map<String, String> filters,
                                            Pageable pageable) {
        if (branchId == null) {
            return Page.empty(pageable);
        }
        return appointmentRepository.search(
                organizationId,
                branchId,
                ReportFilters.uuid(filters, "doctorId"),
                ReportFilters.uuid(filters, "patientId"),
                ReportFilters.text(filters, "status"),
                ReportFilters.instant(filters, "start"),
                ReportFilters.instant(filters, "end"),
                pageable).map(AppointmentReportProvider::toRow);
    }

    private static Map<String, Object> toRow(Appointment appointment) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("appointmentNumber", appointment.getAppointmentNumber());
        row.put("patientId", appointment.getPatientId() == null ? null : appointment.getPatientId().toString());
        row.put("doctorId", appointment.getDoctorId() == null ? null : appointment.getDoctorId().toString());
        row.put("departmentId", appointment.getDepartmentId() == null ? null : appointment.getDepartmentId().toString());
        row.put("status", appointment.getStatus());
        row.put("scheduledStartAt", appointment.getScheduledStartAt() == null ? null : appointment.getScheduledStartAt().toString());
        row.put("scheduledEndAt", appointment.getScheduledEndAt() == null ? null : appointment.getScheduledEndAt().toString());
        row.put("reason", appointment.getReason());
        row.put("createdAt", appointment.getCreatedAt() == null ? null : appointment.getCreatedAt().toString());
        return row;
    }
}