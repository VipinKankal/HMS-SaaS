package com.hms.receptionist.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class DoctorAdviceVerifyRequest {

    @NotBlank
    private UUID adviceId;

    @Size(max = 2000)
    private String notes;

    public UUID getAdviceId() { return adviceId; }
    public void setAdviceId(UUID adviceId) { this.adviceId = adviceId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
