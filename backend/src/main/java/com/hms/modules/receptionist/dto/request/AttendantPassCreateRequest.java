package com.hms.modules.receptionist.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public class AttendantPassCreateRequest {

    @NotNull
    private UUID admissionId;

    @NotBlank
    @Size(max = 200)
    private String attendantName;

    @Size(max = 50)
    private String attendantPhone;

    @Size(max = 100)
    private String attendantRelationship;

    private Instant expiresAt;

    public UUID getAdmissionId() { return admissionId; }
    public void setAdmissionId(UUID admissionId) { this.admissionId = admissionId; }
    public String getAttendantName() { return attendantName; }
    public void setAttendantName(String attendantName) { this.attendantName = attendantName; }
    public String getAttendantPhone() { return attendantPhone; }
    public void setAttendantPhone(String attendantPhone) { this.attendantPhone = attendantPhone; }
    public String getAttendantRelationship() { return attendantRelationship; }
    public void setAttendantRelationship(String attendantRelationship) { this.attendantRelationship = attendantRelationship; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}
