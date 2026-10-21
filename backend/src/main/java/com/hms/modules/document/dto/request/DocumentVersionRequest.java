package com.hms.modules.document.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request to append a new immutable version to an existing document (§40).
 */
public record DocumentVersionRequest(
        @NotBlank @Size(max = 500) String fileName,
        @Size(max = 150) String mimeType,
        @NotBlank String contentBase64
) {
}
