package com.hms.modules.clinical.mapper;

import java.util.Collections;
import java.util.stream.Collectors;

import com.hms.modules.clinical.dto.request.PrescriptionRequest;
import com.hms.modules.clinical.dto.response.PrescriptionResponse;
import com.hms.modules.clinical.entity.Prescription;
import com.hms.modules.clinical.entity.PrescriptionItem;
public final class PrescriptionMapper {

    private PrescriptionMapper() { }

    public static PrescriptionResponse toResponse(Prescription entity, java.util.List<PrescriptionItem> items) {
        return new PrescriptionResponse(
                entity.getId(),
                entity.getPatientId(),
                entity.getOpdVisitId(),
                entity.getDoctorId(),
                entity.getPrescriptionNumber(),
                entity.getStatus(),
                entity.getNotes(),
                entity.getPrescribedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                items == null ? Collections.emptyList() :
                        items.stream().map(PrescriptionItemMapper::toResponse).collect(Collectors.toList()));
    }

    public static void apply(Prescription entity, PrescriptionRequest request) {
        entity.setPrescriptionNumber(request.prescriptionNumber());
        entity.setStatus(request.status());
        entity.setNotes(request.notes());
    }
}
