package com.hms.modules.dicom.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "dicom_studies")
public class DicomStudy {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "radiology_study_id", nullable = true, columnDefinition = "UUID")
    private UUID radiologyStudyId;

    @Column(name = "study_instance_uid", nullable = true, columnDefinition = "VARCHAR(200)")
    private String studyInstanceUid;

    @Column(name = "accession_number", nullable = true, columnDefinition = "VARCHAR(100)")
    private String accessionNumber;

    @Column(name = "patient_id", nullable = true, columnDefinition = "UUID")
    private UUID patientId;

    @Column(name = "pacs_system", nullable = true, columnDefinition = "VARCHAR(100)")
    private String pacsSystem;

    @Column(name = "pacs_study_id", nullable = true, columnDefinition = "VARCHAR(255)")
    private String pacsStudyId;

    @Column(name = "study_date", nullable = true, columnDefinition = "DATE")
    private LocalDate studyDate;

    @Column(name = "study_description", nullable = true, columnDefinition = "VARCHAR(500)")
    private String studyDescription;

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

    public DicomStudy() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getRadiologyStudyId() { return radiologyStudyId; }
    public void setRadiologyStudyId(UUID radiologyStudyId) { this.radiologyStudyId = radiologyStudyId; }

    public String getStudyInstanceUid() { return studyInstanceUid; }
    public void setStudyInstanceUid(String studyInstanceUid) { this.studyInstanceUid = studyInstanceUid; }

    public String getAccessionNumber() { return accessionNumber; }
    public void setAccessionNumber(String accessionNumber) { this.accessionNumber = accessionNumber; }

    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }

    public String getPacsSystem() { return pacsSystem; }
    public void setPacsSystem(String pacsSystem) { this.pacsSystem = pacsSystem; }

    public String getPacsStudyId() { return pacsStudyId; }
    public void setPacsStudyId(String pacsStudyId) { this.pacsStudyId = pacsStudyId; }

    public LocalDate getStudyDate() { return studyDate; }
    public void setStudyDate(LocalDate studyDate) { this.studyDate = studyDate; }

    public String getStudyDescription() { return studyDescription; }
    public void setStudyDescription(String studyDescription) { this.studyDescription = studyDescription; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}