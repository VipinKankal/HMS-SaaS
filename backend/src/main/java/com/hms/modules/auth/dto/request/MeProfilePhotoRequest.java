package com.hms.modules.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MeProfilePhotoRequest(
        @NotBlank @Size(max = 255) String fileName,
        @NotBlank @Size(max = 100) String mimeType,
        @NotBlank @Size(max = 4_194_304) String contentBase64
) {
    @Override public String toString() { return "MeProfilePhotoRequest[redacted]"; }
}
