package com.hms.modules.clinical.dto.request;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record ClinicalNoteRequest(
        UUID authorUserId,
        @Size(max = 100) String noteType,
        @NotBlank @Size(max = 4000) String content,
        @Pattern(regexp = "DRAFT") String status
) { }
