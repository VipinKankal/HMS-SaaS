package com.hms.clinical;

import java.util.Collections;
import java.util.stream.Collectors;

final class PrescriptionMapper {

    private PrescriptionMapper() { }

    static PrescriptionResponse toResponse(Prescription entity, java.util.List<PrescriptionItem> items) {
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

    static void apply(Prescription entity, PrescriptionRequest request) {
        entity.setPrescriptionNumber(request.prescriptionNumber());
        entity.setStatus(request.status());
        entity.setNotes(request.notes());
    }
}
