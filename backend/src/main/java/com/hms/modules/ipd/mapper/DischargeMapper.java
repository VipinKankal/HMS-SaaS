package com.hms.modules.ipd.mapper;

import com.hms.modules.ipd.dto.request.DischargeRequest;
import com.hms.modules.ipd.dto.response.DischargeResponse;
import com.hms.modules.ipd.entity.Discharge;
public final class DischargeMapper {

    private DischargeMapper() { }

    public static DischargeResponse toResponse(Discharge entity) {
        return new DischargeResponse(
                entity.getId(),
                entity.getAdmissionId(),
                entity.getDischargeNumber(),
                entity.getDischargeType(),
                entity.getDiagnosisSummary(),
                entity.getTreatmentSummary(),
                entity.getDischargeCondition(),
                entity.getInstructions(),
                entity.getFollowUpInstructions(),
                entity.getStatus(),
                entity.getEffectiveDischargeAt(),
                entity.getFinalizedBy(),
                entity.getFinalizedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getFinalizedByName(),
                entity.getFinalizedByRole());
    }

    public static void apply(Discharge entity, DischargeRequest request) {
        entity.setDischargeType(request.dischargeType());
        entity.setDiagnosisSummary(request.diagnosisSummary());
        entity.setTreatmentSummary(request.treatmentSummary());
        entity.setDischargeCondition(request.dischargeCondition());
        entity.setInstructions(request.instructions());
        entity.setFollowUpInstructions(request.followUpInstructions());
        entity.setEffectiveDischargeAt(request.effectiveDischargeAt());
    }
}
