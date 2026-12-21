package com.hms.modules.radiology.mapper;

import com.hms.modules.radiology.dto.request.RadiologyOrderRequest;
import com.hms.modules.radiology.dto.response.RadiologyOrderResponse;
import com.hms.modules.radiology.entity.RadiologyOrder;
public final class RadiologyOrderMapper {

    private RadiologyOrderMapper() { }

    public static RadiologyOrderResponse toResponse(RadiologyOrder entity) {
        return toResponse(entity, null);
    }

    public static RadiologyOrderResponse toResponse(RadiologyOrder entity, String billingStatus) {
        return toResponse(entity, billingStatus, null);
    }

    public static RadiologyOrderResponse toResponse(
            RadiologyOrder entity, String billingStatus, java.util.UUID patientBillId) {
        return new RadiologyOrderResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getPatientId(),
                entity.getOpdVisitId(),
                entity.getAdmissionId(),
                entity.getProcedureId(),
                entity.getOrderedBy(),
                entity.getAccessionNumber(),
                entity.getStatus(),
                entity.getPriority(),
                entity.getClinicalIndication(),
                entity.getOrderedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                billingStatus,
                patientBillId,
                entity.getDisplayedBookingAt());
    }

    public static void apply(RadiologyOrder entity, RadiologyOrderRequest request) {
        entity.setPatientId(request.patientId());
        entity.setOpdVisitId(request.opdVisitId());
        entity.setAdmissionId(request.admissionId());
        entity.setProcedureId(request.procedureId());
        entity.setOrderedBy(request.orderedBy());
        entity.setPriority(request.priority());
        entity.setClinicalIndication(request.clinicalIndication());
        entity.setDisplayedBookingAt(request.displayedBookingAt());
    }
}