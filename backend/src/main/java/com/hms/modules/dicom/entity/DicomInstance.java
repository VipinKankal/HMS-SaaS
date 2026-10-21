package com.hms.modules.dicom.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "dicom_instances")
public class DicomInstance {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "dicom_series_id", nullable = true, columnDefinition = "UUID")
    private UUID dicomSeriesId;

    @Column(name = "sop_instance_uid", nullable = true, columnDefinition = "VARCHAR(200)")
    private String sopInstanceUid;

    @Column(name = "instance_number", nullable = true, columnDefinition = "VARCHAR(50)")
    private String instanceNumber;

    @Column(name = "pacs_instance_id", nullable = true, columnDefinition = "VARCHAR(255)")
    private String pacsInstanceId;

    @Column(name = "storage_reference", nullable = true, columnDefinition = "VARCHAR(1000)")
    private String storageReference;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public DicomInstance() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getDicomSeriesId() { return dicomSeriesId; }
    public void setDicomSeriesId(UUID dicomSeriesId) { this.dicomSeriesId = dicomSeriesId; }

    public String getSopInstanceUid() { return sopInstanceUid; }
    public void setSopInstanceUid(String sopInstanceUid) { this.sopInstanceUid = sopInstanceUid; }

    public String getInstanceNumber() { return instanceNumber; }
    public void setInstanceNumber(String instanceNumber) { this.instanceNumber = instanceNumber; }

    public String getPacsInstanceId() { return pacsInstanceId; }
    public void setPacsInstanceId(String pacsInstanceId) { this.pacsInstanceId = pacsInstanceId; }

    public String getStorageReference() { return storageReference; }
    public void setStorageReference(String storageReference) { this.storageReference = storageReference; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}