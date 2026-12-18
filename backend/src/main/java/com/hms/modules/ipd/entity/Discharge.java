package com.hms.modules.ipd.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "discharges")
public class Discharge {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "admission_id", nullable = true, columnDefinition = "UUID")
    private UUID admissionId;

    @Column(name = "discharge_number", nullable = true, columnDefinition = "VARCHAR(100)")
    private String dischargeNumber;

    @Column(name = "discharge_type", nullable = true, columnDefinition = "VARCHAR(100)")
    private String dischargeType;

    @Column(name = "discharge_reason", nullable = true, columnDefinition = "TEXT")
    private String dischargeReason;

    @Column(name = "handover_received_by", nullable = true, columnDefinition = "VARCHAR(200)")
    private String handoverReceivedBy;

    @Column(name = "handover_relationship", nullable = true, columnDefinition = "VARCHAR(30)")
    private String handoverRelationship;

    @Column(name = "handover_contact_number", nullable = true, columnDefinition = "VARCHAR(30)")
    private String handoverContactNumber;

    @Column(name = "diagnosis_summary", nullable = true, columnDefinition = "TEXT")
    private String diagnosisSummary;

    @Column(name = "treatment_summary", nullable = true, columnDefinition = "TEXT")
    private String treatmentSummary;

    @Column(name = "discharge_condition", nullable = true, columnDefinition = "TEXT")
    private String dischargeCondition;

    @Column(name = "instructions", nullable = true, columnDefinition = "TEXT")
    private String instructions;

    @Column(name = "follow_up_instructions", nullable = true, columnDefinition = "TEXT")
    private String followUpInstructions;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "effective_discharge_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant effectiveDischargeAt;

    @Column(name = "finalized_by", nullable = true, columnDefinition = "UUID")
    private UUID finalizedBy;

    @Column(name = "finalized_by_name", nullable = true, length = 300)
    private String finalizedByName;

    @Column(name = "finalized_by_role", nullable = true, length = 200)
    private String finalizedByRole;

    @Column(name = "finalized_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant finalizedAt;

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

    public Discharge() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getAdmissionId() { return admissionId; }
    public void setAdmissionId(UUID admissionId) { this.admissionId = admissionId; }

    public String getDischargeNumber() { return dischargeNumber; }
    public void setDischargeNumber(String dischargeNumber) { this.dischargeNumber = dischargeNumber; }

    public String getDischargeType() { return dischargeType; }
    public void setDischargeType(String dischargeType) { this.dischargeType = dischargeType; }

    public String getDischargeReason() { return dischargeReason; }
    public void setDischargeReason(String dischargeReason) { this.dischargeReason = dischargeReason; }

    public String getHandoverReceivedBy() { return handoverReceivedBy; }
    public void setHandoverReceivedBy(String handoverReceivedBy) { this.handoverReceivedBy = handoverReceivedBy; }

    public String getHandoverRelationship() { return handoverRelationship; }
    public void setHandoverRelationship(String handoverRelationship) { this.handoverRelationship = handoverRelationship; }

    public String getHandoverContactNumber() { return handoverContactNumber; }
    public void setHandoverContactNumber(String handoverContactNumber) { this.handoverContactNumber = handoverContactNumber; }

    public String getDiagnosisSummary() { return diagnosisSummary; }
    public void setDiagnosisSummary(String diagnosisSummary) { this.diagnosisSummary = diagnosisSummary; }

    public String getTreatmentSummary() { return treatmentSummary; }
    public void setTreatmentSummary(String treatmentSummary) { this.treatmentSummary = treatmentSummary; }

    public String getDischargeCondition() { return dischargeCondition; }
    public void setDischargeCondition(String dischargeCondition) { this.dischargeCondition = dischargeCondition; }

    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }

    public String getFollowUpInstructions() { return followUpInstructions; }
    public void setFollowUpInstructions(String followUpInstructions) { this.followUpInstructions = followUpInstructions; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getEffectiveDischargeAt() { return effectiveDischargeAt; }
    public void setEffectiveDischargeAt(Instant effectiveDischargeAt) { this.effectiveDischargeAt = effectiveDischargeAt; }

    public UUID getFinalizedBy() { return finalizedBy; }
    public void setFinalizedBy(UUID finalizedBy) { this.finalizedBy = finalizedBy; }

    public String getFinalizedByName() { return finalizedByName; }
    public void setFinalizedByName(String finalizedByName) { this.finalizedByName = finalizedByName; }

    public String getFinalizedByRole() { return finalizedByRole; }
    public void setFinalizedByRole(String finalizedByRole) { this.finalizedByRole = finalizedByRole; }

    public Instant getFinalizedAt() { return finalizedAt; }
    public void setFinalizedAt(Instant finalizedAt) { this.finalizedAt = finalizedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}