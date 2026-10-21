package com.hms.modules.receptionist.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public class ShiftHandoverResponse {

    private UUID id;
    private UUID organizationId;
    private UUID branchId;
    private LocalDate shiftDate;
    private UUID handedOverBy;
    private UUID handedOverTo;
    private String notes;
    private Integer openItemsCount;
    private String status;
    private Instant submittedAt;
    private Instant acknowledgedAt;
    private UUID acknowledgedBy;
    private Instant createdAt;
    private Instant updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public LocalDate getShiftDate() { return shiftDate; }
    public void setShiftDate(LocalDate shiftDate) { this.shiftDate = shiftDate; }
    public UUID getHandedOverBy() { return handedOverBy; }
    public void setHandedOverBy(UUID handedOverBy) { this.handedOverBy = handedOverBy; }
    public UUID getHandedOverTo() { return handedOverTo; }
    public void setHandedOverTo(UUID handedOverTo) { this.handedOverTo = handedOverTo; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Integer getOpenItemsCount() { return openItemsCount; }
    public void setOpenItemsCount(Integer openItemsCount) { this.openItemsCount = openItemsCount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(Instant acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
    public UUID getAcknowledgedBy() { return acknowledgedBy; }
    public void setAcknowledgedBy(UUID acknowledgedBy) { this.acknowledgedBy = acknowledgedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
