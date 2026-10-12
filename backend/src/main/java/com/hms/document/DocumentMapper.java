package com.hms.document;

/**
 * Maps document entities to transport-safe views. Storage keys are deliberately omitted (§46).
 */
final class DocumentMapper {

    private DocumentMapper() {
    }

    static DocumentResponse toResponse(Document document, DocumentVersion currentVersion) {
        return new DocumentResponse(
                document.getId(),
                document.getOrganizationId(),
                document.getBranchId(),
                document.getPatientId(),
                document.getDocumentTypeId(),
                document.getEntityType(),
                document.getEntityId(),
                document.getTitle(),
                currentVersion != null ? currentVersion.getFileName() : document.getFileName(),
                currentVersion != null ? currentVersion.getMimeType() : document.getMimeType(),
                currentVersion != null ? currentVersion.getFileSize() : document.getFileSize(),
                document.getStorageProvider(),
                document.getStatus(),
                document.getVisibility(),
                currentVersion != null ? currentVersion.getVersionNumber() : null,
                currentVersion != null ? currentVersion.getChecksum() : null,
                document.getCreatedAt(),
                document.getUpdatedAt());
    }
}
