package com.hms.modules.master.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ServiceCustomValueRequest(@NotBlank @Size(max = 100) String fieldKey,
                                        @NotBlank @Size(max = 500) String customValue) { }
