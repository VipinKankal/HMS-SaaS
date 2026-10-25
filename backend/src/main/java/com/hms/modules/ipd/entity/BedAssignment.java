package com.hms.modules.ipd.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "bed_assignments")
public class BedAssignment {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "admission_id", nullable = true, columnDefinition = "UUID")
    private UUID admissionId;

    @Column(name = "bed_id", nullable = true, columnDefinition = "UUID")
    private UUID bedId;

    @Column(name = "assigned_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant assignedAt;

    @Column(name = "released_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant releasedAt;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "assigned_by", nullable = true, columnDefinition = "UUID")
    private UUID assignedBy;

    @Column(name = "release_reason", nullable = true, columnDefinition = "VARCHAR(500)")
    private String releaseReason;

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

    public BedAssignment() { }

    @Column(name="ipd_tariff_version_id") private UUID ipdTariffVersionId;
    @Column(name="ipd_daily_tariff", precision=19, scale=4) private java.math.BigDecimal ipdDailyTariff;
    @Column(name="ipd_currency_code", columnDefinition="CHAR(3)")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.CHAR)
    private String ipdCurrencyCode;
    @Column(name="ipd_scope_branch_id") private UUID ipdScopeBranchId;
    public UUID getIpdTariffVersionId() { return ipdTariffVersionId; }
    public void setIpdTariffVersionId(UUID value) { ipdTariffVersionId=value; }
    public java.math.BigDecimal getIpdDailyTariff() { return ipdDailyTariff; }
    public void setIpdDailyTariff(java.math.BigDecimal value) { ipdDailyTariff=value; }
    public String getIpdCurrencyCode() { return ipdCurrencyCode; }
    public void setIpdCurrencyCode(String value) { ipdCurrencyCode=value; }
    public UUID getIpdScopeBranchId() { return ipdScopeBranchId; }
    public void setIpdScopeBranchId(UUID value) { ipdScopeBranchId=value; }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getAdmissionId() { return admissionId; }
    public void setAdmissionId(UUID admissionId) { this.admissionId = admissionId; }

    public UUID getBedId() { return bedId; }
    public void setBedId(UUID bedId) { this.bedId = bedId; }

    public Instant getAssignedAt() { return assignedAt; }
    public void setAssignedAt(Instant assignedAt) { this.assignedAt = assignedAt; }

    public Instant getReleasedAt() { return releasedAt; }
    public void setReleasedAt(Instant releasedAt) { this.releasedAt = releasedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public UUID getAssignedBy() { return assignedBy; }
    public void setAssignedBy(UUID assignedBy) { this.assignedBy = assignedBy; }

    public String getReleaseReason() { return releaseReason; }
    public void setReleaseReason(String releaseReason) { this.releaseReason = releaseReason; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
