package com.hms.modules.document.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Request to create a document and its first version. The storage key, size, checksum,
 * provider and version number are always derived on the server (§46, §58).
 */
public record DocumentCreateRequest(
        UUID patientId,
        UUID documentTypeId,
        @Size(max = 100) String entityType,
        UUID entityId,
        @Size(max = 300) String title,
        @NotBlank @Size(max = 500) String fileName,
        @Size(max = 150) String mimeType,
        @Size(max = 50) String visibility,
        @NotBlank String contentBase64
) {
}
