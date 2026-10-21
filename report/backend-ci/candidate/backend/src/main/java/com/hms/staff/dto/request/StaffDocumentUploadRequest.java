package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Secure staff document upload metadata; the file body is base64-encoded like other documents. */
public record StaffDocumentUploadRequest(
        @NotNull UUID staffId,
        @NotBlank @Pattern(regexp = "QUALIFICATION|PROFESSIONAL_LICENSE|JOINING_DOCUMENT|IDENTITY_VERIFICATION|OTHER")
        String category,
        @NotBlank @Size(max = 300) String title,
        @NotBlank @Size(max = 500) String fileName,
        @Size(max = 150) String mimeType,
        @NotBlank String contentBase64
) {
    @Override public String toString() { return "StaffDocumentUploadRequest[redacted]"; }
}
