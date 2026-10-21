package com.hms.modules.document.mapper;

import com.hms.modules.document.dto.response.DocumentResponse;
import com.hms.modules.document.dto.response.DocumentVersionResponse;
import com.hms.modules.document.entity.Document;
import com.hms.modules.document.entity.DocumentVersion;
/**
 * Maps document entities to transport-safe views. Storage keys are deliberately omitted (§46).
 */
public final class DocumentMapper {

    private DocumentMapper() {
    }

    public static DocumentResponse toResponse(Document document, DocumentVersion currentVersion) {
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

    public static DocumentVersionResponse toVersionResponse(DocumentVersion version) {
        return new DocumentVersionResponse(
                version.getId(),
                version.getDocumentId(),
                version.getVersionNumber(),
                version.getFileName(),
                version.getMimeType(),
                version.getFileSize(),
                version.getChecksum(),
                version.getCreatedBy(),
                version.getCreatedAt());
    }
}
