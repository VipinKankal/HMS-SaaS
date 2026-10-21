package com.hms.modules.opd.mapper;

import com.hms.modules.opd.dto.request.OpdVisitRequest;
import com.hms.modules.opd.dto.response.OpdVisitResponse;
import com.hms.modules.opd.entity.OpdVisit;
public final class OpdVisitMapper {

    private OpdVisitMapper() { }

    public static OpdVisitResponse toResponse(OpdVisit entity) {
        return new OpdVisitResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getPatientId(),
                entity.getDoctorId(),
                entity.getDepartmentId(),
                entity.getAppointmentId(),
                entity.getVisitTypeId(),
                entity.getVisitNumber(),
                entity.getStatus(),
                entity.getCheckInAt(),
                entity.getConsultationStartedAt(),
                entity.getCompletedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(OpdVisit entity, OpdVisitRequest request) {
        entity.setOrganizationId(request.organizationId());
        entity.setBranchId(request.branchId());
        entity.setPatientId(request.patientId());
        entity.setDoctorId(request.doctorId());
        entity.setDepartmentId(request.departmentId());
        entity.setAppointmentId(request.appointmentId());
        entity.setVisitTypeId(request.visitTypeId());
        entity.setStatus(request.status());
        entity.setCheckInAt(request.checkInAt());
    }
}