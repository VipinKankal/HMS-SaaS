package com.hms.modules.patient.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "patient_family_relationships")
public class PatientFamilyRelationship {
    @Id private UUID id;
    @Column(name = "organization_id", nullable = false) private UUID organizationId;
    @Column(name = "patient_id", nullable = false) private UUID patientId;
    @Column(name = "related_patient_id", nullable = false) private UUID relatedPatientId;
    @Column(name = "relationship_type", nullable = false) private String relationshipType;
    @Column(name = "verification_status", nullable = false) private String verificationStatus;
    @Column(name = "created_by", nullable = false) private UUID createdBy;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @PrePersist void assignId() { if (id == null) id = UUID.randomUUID(); }
    public UUID getId() { return id; } public UUID getOrganizationId() { return organizationId; } public void setOrganizationId(UUID v) { organizationId=v; }
    public UUID getPatientId() { return patientId; } public void setPatientId(UUID v) { patientId=v; }
    public UUID getRelatedPatientId() { return relatedPatientId; } public void setRelatedPatientId(UUID v) { relatedPatientId=v; }
    public String getRelationshipType() { return relationshipType; } public void setRelationshipType(String v) { relationshipType=v; }
    public String getVerificationStatus() { return verificationStatus; } public void setVerificationStatus(String v) { verificationStatus=v; }
    public UUID getCreatedBy() { return createdBy; } public void setCreatedBy(UUID v) { createdBy=v; }
    public Instant getCreatedAt() { return createdAt; } public void setCreatedAt(Instant v) { createdAt=v; }
    public Instant getUpdatedAt() { return updatedAt; } public void setUpdatedAt(Instant v) { updatedAt=v; }
}
