package com.hms.modules.dicom.dto.response;

import java.util.UUID;

/**
 * Controlled, short-lived viewer access to a DICOM study (§58).
 */
public record PacsViewerResponse(UUID dicomStudyId, String studyInstanceUid, String viewerUrl) {
}
