package com.hms.modules.clinical.dto.request;

import jakarta.validation.constraints.Size;

import java.util.List;

public record PrescriptionRequest(
        @Size(max = 100) String prescriptionNumber,
        @Size(max = 30) String status,
        @Size(max = 1000) String notes,
        @jakarta.validation.Valid @Size(max = 100) List<PrescriptionItemRequest> items
) { }
