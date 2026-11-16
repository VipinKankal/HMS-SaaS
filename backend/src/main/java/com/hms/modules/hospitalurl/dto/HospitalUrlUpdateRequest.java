package com.hms.modules.hospitalurl.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record HospitalUrlUpdateRequest(
        @NotBlank @Size(max = 63) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") String urlSlug,
        @NotBlank @Size(max = 63) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") String expectedUrlSlug) {}
