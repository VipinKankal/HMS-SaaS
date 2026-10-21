package com.hms.modules.clinical.mapper;

import com.hms.modules.clinical.dto.request.DiagnosisRequest;
import com.hms.modules.clinical.dto.response.DiagnosisResponse;
import com.hms.modules.clinical.entity.Diagnosis;
public final class DiagnosisMapper {

    private DiagnosisMapper() { }

    public static DiagnosisResponse toResponse(Diagnosis entity) {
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

    public static void apply(Diagnosis entity, DiagnosisRequest request) {
        entity.setDiagnosisMasterId(request.diagnosisMasterId());
        entity.setCodeSnapshot(request.codeSnapshot());
        entity.setNameSnapshot(request.nameSnapshot());
        entity.setDiagnosisType(request.diagnosisType());
        entity.setStatus(request.status());
    }
}
