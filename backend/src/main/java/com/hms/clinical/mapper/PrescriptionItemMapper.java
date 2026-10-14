package com.hms.clinical.mapper;

import com.hms.clinical.dto.request.PrescriptionItemRequest;
import com.hms.clinical.dto.response.PrescriptionItemResponse;
import com.hms.clinical.entity.PrescriptionItem;
public final class PrescriptionItemMapper {

    private PrescriptionItemMapper() { }

    public static PrescriptionItemResponse toResponse(PrescriptionItem entity) {
        return new PrescriptionItemResponse(
                entity.getId(),
                entity.getPrescriptionId(),
                entity.getMedicineName(),
                entity.getDosage(),
                entity.getFrequency(),
                entity.getRoute(),
                entity.getDurationValue(),
                entity.getDurationUnit(),
                entity.getQuantity(),
                entity.getInstructions(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(PrescriptionItem entity, PrescriptionItemRequest request) {
        entity.setMedicineName(request.medicineName());
        entity.setDosage(request.dosage());
        entity.setFrequency(request.frequency());
        entity.setRoute(request.route());
        entity.setDurationValue(request.durationValue());
        entity.setDurationUnit(request.durationUnit());
        entity.setQuantity(request.quantity());
        entity.setInstructions(request.instructions());
    }
}