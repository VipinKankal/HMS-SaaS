package com.hms.clinical;

final class ClinicalNoteMapper {

    private ClinicalNoteMapper() { }

    static ClinicalNoteResponse toResponse(ClinicalNote entity) {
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

    static void apply(ClinicalNote entity, ClinicalNoteRequest request) {
        entity.setAuthorUserId(request.authorUserId());
        entity.setNoteType(request.noteType());
        entity.setContent(request.content());
        entity.setStatus(request.status());
    }
}