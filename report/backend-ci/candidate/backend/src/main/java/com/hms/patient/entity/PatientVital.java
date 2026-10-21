package com.hms.modules.patient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;
import java.math.BigDecimal;

@Entity
@Table(name = "patient_vitals")
public class PatientVital {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "patient_id", nullable = true, columnDefinition = "UUID")
    private UUID patientId;

    @Column(name = "opd_visit_id", nullable = true, columnDefinition = "UUID")
    private UUID opdVisitId;

    @Column(name = "admission_id", nullable = true, columnDefinition = "UUID")
    private UUID admissionId;

    @Column(name = "recorded_by", nullable = true, columnDefinition = "UUID")
    private UUID recordedBy;

    @Column(name = "recorded_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant recordedAt;

    @Column(name = "temperature", nullable = true, columnDefinition = "NUMERIC(6,2)")
    private BigDecimal temperature;

    @Column(name = "pulse_rate", nullable = true, columnDefinition = "INTEGER")
    private Integer pulseRate;

    @Column(name = "respiratory_rate", nullable = true, columnDefinition = "INTEGER")
    private Integer respiratoryRate;

    @Column(name = "systolic_bp", nullable = true, columnDefinition = "INTEGER")
    private Integer systolicBp;

    @Column(name = "diastolic_bp", nullable = true, columnDefinition = "INTEGER")
    private Integer diastolicBp;

    @Column(name = "spo2", nullable = true, columnDefinition = "NUMERIC(5,2)")
    private BigDecimal spo2;

    @Column(name = "weight", nullable = true, columnDefinition = "NUMERIC(8,3)")
    private BigDecimal weight;

    @Column(name = "height", nullable = true, columnDefinition = "NUMERIC(8,3)")
    private BigDecimal height;

    @Column(name = "notes", nullable = true, columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public PatientVital() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }

    public UUID getOpdVisitId() { return opdVisitId; }
    public void setOpdVisitId(UUID opdVisitId) { this.opdVisitId = opdVisitId; }

    public UUID getAdmissionId() { return admissionId; }
    public void setAdmissionId(UUID admissionId) { this.admissionId = admissionId; }

    public UUID getRecordedBy() { return recordedBy; }
    public void setRecordedBy(UUID recordedBy) { this.recordedBy = recordedBy; }

    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }

    public BigDecimal getTemperature() { return temperature; }
    public void setTemperature(BigDecimal temperature) { this.temperature = temperature; }

    public Integer getPulseRate() { return pulseRate; }
    public void setPulseRate(Integer pulseRate) { this.pulseRate = pulseRate; }

    public Integer getRespiratoryRate() { return respiratoryRate; }
    public void setRespiratoryRate(Integer respiratoryRate) { this.respiratoryRate = respiratoryRate; }

    public Integer getSystolicBp() { return systolicBp; }
    public void setSystolicBp(Integer systolicBp) { this.systolicBp = systolicBp; }

    public Integer getDiastolicBp() { return diastolicBp; }
    public void setDiastolicBp(Integer diastolicBp) { this.diastolicBp = diastolicBp; }

    public BigDecimal getSpo2() { return spo2; }
    public void setSpo2(BigDecimal spo2) { this.spo2 = spo2; }

    public BigDecimal getWeight() { return weight; }
    public void setWeight(BigDecimal weight) { this.weight = weight; }

    public BigDecimal getHeight() { return height; }
    public void setHeight(BigDecimal height) { this.height = height; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

}