package com.hms.modules.clinical.mapper;

import com.hms.modules.clinical.dto.request.ClinicalNoteRequest;
import com.hms.modules.clinical.dto.response.ClinicalNoteResponse;
import com.hms.modules.clinical.entity.ClinicalNote;
public final class ClinicalNoteMapper {

    private ClinicalNoteMapper() { }

    public static ClinicalNoteResponse toResponse(ClinicalNote entity) {
        return new ClinicalNoteResponse(
                entity.getId(),
                entity.getPatientId(),
                entity.getOpdVisitId(),
                entity.getConsultationId(),
                entity.getAuthorUserId(),
                entity.getNoteType(),
                entity.getContent(),
                entity.getVersionNumber(),
                entity.getStatus(),
                entity.getFinalizedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(ClinicalNote entity, ClinicalNoteRequest request) {
        entity.setAuthorUserId(request.authorUserId());
        entity.setNoteType(request.noteType());
        entity.setContent(request.content());
        entity.setStatus(request.status());
    }
}