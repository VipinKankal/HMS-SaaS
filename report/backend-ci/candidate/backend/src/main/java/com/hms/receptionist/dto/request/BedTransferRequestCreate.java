package com.hms.modules.receptionist.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class BedTransferRequestCreate {

    @NotNull
    private UUID admissionId;

    @NotNull
    private UUID toBedId;

    @NotBlank
    @Size(max = 1000)
    private String reason;

    public UUID getAdmissionId() { return admissionId; }
    public void setAdmissionId(UUID admissionId) { this.admissionId = admissionId; }
    public UUID getToBedId() { return toBedId; }
    public void setToBedId(UUID toBedId) { this.toBedId = toBedId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
