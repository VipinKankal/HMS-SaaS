package com.hms.modules.ipd.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "beds")
public class Bed {
    @jakarta.persistence.Column(name = "deleted_at") private java.time.Instant deletedAt;
    public java.time.Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(java.time.Instant deletedAt) { this.deletedAt = deletedAt; }

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "ward_id", nullable = true, columnDefinition = "UUID")
    private UUID wardId;

    @Column(name = "room_id", nullable = true, columnDefinition = "UUID")
    private UUID roomId;

    @Column(name = "bed_number", nullable = true, columnDefinition = "VARCHAR(50)")
    private String bedNumber;

    @Column(name = "service_code", nullable = false, length = 50)
    private String serviceCode;

    @Column(name = "bed_type", nullable = true, columnDefinition = "VARCHAR(100)")
    private String bedType;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @Column(name = "active", columnDefinition = "BOOLEAN")
    private boolean active = true;

    @Column(name = "eligibility", columnDefinition = "VARCHAR(30)")
    private String eligibility;

    @Column(name = "equipment", columnDefinition = "VARCHAR(500)")
    private String equipment;

    @Column(name = "notes", columnDefinition = "VARCHAR(2000)")
    private String notes;

    @Column(name = "created_by", columnDefinition = "UUID")
    private UUID createdBy;

    @Column(name = "facility_setup_id", columnDefinition = "UUID")
    private UUID facilitySetupId;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public Bed() { }
    public String getServiceCode() { return serviceCode; }
    public void setServiceCode(String value) { serviceCode = value; }
    public boolean getActive() { return active; }
    public void setActive(boolean value) { this.active = value; }
    public String getEligibility() { return eligibility; }
    public void setEligibility(String value) { this.eligibility = value; }
    public String getEquipment() { return equipment; }
    public void setEquipment(String value) { this.equipment = value; }
    public String getNotes() { return notes; }
    public void setNotes(String value) { this.notes = value; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID value) { this.createdBy = value; }
    public UUID getFacilitySetupId() { return facilitySetupId; }
    public void setFacilitySetupId(UUID value) { this.facilitySetupId = value; }


    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getWardId() { return wardId; }
    public void setWardId(UUID wardId) { this.wardId = wardId; }

    public UUID getRoomId() { return roomId; }
    public void setRoomId(UUID roomId) { this.roomId = roomId; }

    public String getBedNumber() { return bedNumber; }
    public void setBedNumber(String bedNumber) { this.bedNumber = bedNumber; }

    public String getBedType() { return bedType; }
    public void setBedType(String bedType) { this.bedType = bedType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
