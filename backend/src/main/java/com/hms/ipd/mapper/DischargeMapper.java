package com.hms.ipd.mapper;

import com.hms.ipd.dto.request.DischargeRequest;
import com.hms.ipd.dto.response.DischargeResponse;
import com.hms.ipd.entity.Discharge;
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
                entity.getFinalizedBy(),
                entity.getFinalizedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(Discharge entity, DischargeRequest request) {
        entity.setDischargeType(request.dischargeType());
        entity.setDiagnosisSummary(request.diagnosisSummary());
        entity.setTreatmentSummary(request.treatmentSummary());
        entity.setDischargeCondition(request.dischargeCondition());
        entity.setInstructions(request.instructions());
        entity.setFollowUpInstructions(request.followUpInstructions());
    }
}
