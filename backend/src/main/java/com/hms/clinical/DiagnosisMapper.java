package com.hms.clinical;

final class DiagnosisMapper {

    private DiagnosisMapper() { }

    static DiagnosisResponse toResponse(Diagnosis entity) {
        return new DiagnosisResponse(
                entity.getId(),
                entity.getPatientId(),
                entity.getOpdVisitId(),
                entity.getDiagnosisMasterId(),
                entity.getCodeSnapshot(),
                entity.getNameSnapshot(),
                entity.getDiagnosisType(),
                entity.getStatus(),
entity.getDiagnosedBy(),
                entity.getDiagnosedAt(),
                entity.getResolvedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(Diagnosis entity, DiagnosisRequest request) {
        entity.setDiagnosisMasterId(request.diagnosisMasterId());
        entity.setCodeSnapshot(request.codeSnapshot());
        entity.setNameSnapshot(request.nameSnapshot());
        entity.setDiagnosisType(request.diagnosisType());
        entity.setStatus(request.status());
    }
}
