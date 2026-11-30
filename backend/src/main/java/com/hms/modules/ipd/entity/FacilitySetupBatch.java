package com.hms.modules.ipd.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "facility_setup_batches")
public class FacilitySetupBatch {
    public static final String IN_PROGRESS = "IN_PROGRESS";
    public static final String SETUP_COMPLETED = "SETUP_COMPLETED";

    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    private UUID id;

    @Column(name = "branch_id", nullable = false, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "setup_status", nullable = false, length = 30)
    private String setupStatus;

    @Column(name = "created_by", nullable = false, columnDefinition = "UUID")
    private UUID createdBy;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "completed_by", columnDefinition = "UUID")
    private UUID completedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FacilitySetupBatch() { }

    public UUID getId() { return id; }
    public UUID getBranchId() { return branchId; }
    public String getSetupStatus() { return setupStatus; }
}
