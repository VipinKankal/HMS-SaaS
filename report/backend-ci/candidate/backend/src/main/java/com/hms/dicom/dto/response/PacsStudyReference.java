package com.hms.modules.dicom.dto.response;

/**
 * Identifier returned by the PACS after a study reference is created or resolved.
 */
public record PacsStudyReference(
        String studyInstanceUid,
        String pacsStudyId,
        String pacsSystem) {
}
