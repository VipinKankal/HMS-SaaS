package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RoomRequest(
        @NotNull UUID wardId,
        @NotBlank @Size(max = 50) String roomNumber,
        @Size(max = 100) String roomType,
        @Size(max = 30) String status
) { }
