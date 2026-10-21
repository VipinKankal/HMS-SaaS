package com.hms.modules.organization.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Server-side confirmation that binds a permanent-delete request to the selected organization. */
public record OrganizationPermanentDeleteRequest(
        @NotBlank @Size(max = 250) String organizationName
) { }
