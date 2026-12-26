package com.hms.modules.clinical.mapper;

import com.hms.modules.clinical.dto.request.PrescriptionItemRequest;
import com.hms.modules.clinical.dto.response.PrescriptionItemResponse;
import com.hms.modules.clinical.entity.PrescriptionItem;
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
                entity.getUpdatedAt(),
                entity.getFoodTiming());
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