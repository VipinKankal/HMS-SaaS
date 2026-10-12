package com.hms.ipd;

final class DischargeMapper {

    private DischargeMapper() { }

    static DischargeResponse toResponse(Discharge entity) {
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

    static void apply(Discharge entity, DischargeRequest request) {
        entity.setDischargeType(request.dischargeType());
        entity.setDiagnosisSummary(request.diagnosisSummary());
        entity.setTreatmentSummary(request.treatmentSummary());
        entity.setDischargeCondition(request.dischargeCondition());
        entity.setInstructions(request.instructions());
        entity.setFollowUpInstructions(request.followUpInstructions());
    }
}
