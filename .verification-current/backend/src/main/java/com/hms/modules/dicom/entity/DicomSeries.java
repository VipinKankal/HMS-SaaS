package com.hms.modules.dicom.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "dicom_series")
public class DicomSeries {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;
    @Column(name = "dicom_study_id", nullable = true)
    private UUID dicomStudyId;
    @Column(name = "series_instance_uid", nullable = true)
    private String seriesInstanceUid;
    @Column(name = "series_number", nullable = true)
    private String seriesNumber;
    @Column(name = "modality", nullable = true)
    private String modality;
    @Column(name = "series_description", nullable = true)
    private String seriesDescription;
    @Column(name = "pacs_series_id", nullable = true)
    private String pacsSeriesId;
    @Column(name = "status", nullable = true)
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

    public DicomSeries() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getDicomstudyid() { return dicomStudyId; }
    public void setDicomstudyid(UUID dicomStudyId) { this.dicomStudyId = dicomStudyId; }

    public String getSeriesinstanceuid() { return seriesInstanceUid; }
    public void setSeriesinstanceuid(String seriesInstanceUid) { this.seriesInstanceUid = seriesInstanceUid; }

    public String getSeriesnumber() { return seriesNumber; }
    public void setSeriesnumber(String seriesNumber) { this.seriesNumber = seriesNumber; }

    public String getModality() { return modality; }
    public void setModality(String modality) { this.modality = modality; }

    public String getSeriesdescription() { return seriesDescription; }
    public void setSeriesdescription(String seriesDescription) { this.seriesDescription = seriesDescription; }

    public String getPacsseriesid() { return pacsSeriesId; }
    public void setPacsseriesid(String pacsSeriesId) { this.pacsSeriesId = pacsSeriesId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedat() { return createdAt; }
    public void setCreatedat(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedat() { return updatedAt; }
    public void setUpdatedat(Instant updatedAt) { this.updatedAt = updatedAt; }

}

