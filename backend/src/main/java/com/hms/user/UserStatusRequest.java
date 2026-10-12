package com.hms.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserStatusRequest(
        @NotBlank @Size(max = 30) String status
) { }
