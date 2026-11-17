package com.hms.modules.ipdpackage.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ipd_packages")
public class IpdPackage {
    @jakarta.persistence.Column(name = "deleted_at") private java.time.Instant deletedAt;
    public java.time.Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(java.time.Instant deletedAt) { this.deletedAt = deletedAt; }
    @Id private UUID id;
    @Column(name="organization_id", nullable=false) private UUID organizationId;
    @Column(name="branch_id", nullable=false) private UUID branchId;
    @Column(nullable=false, length=50) private String code;
    @Column(name="current_version", nullable=false) private Integer currentVersion;
    @Column(name="catalog_status", nullable=false, length=20) private String catalogStatus;
    @Column(name="created_by", nullable=false) private UUID createdBy;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    @Column(name="updated_at", nullable=false) private Instant updatedAt;
    @Version @Column(name="row_version", nullable=false) private Long rowVersion;
    @PrePersist void init() { if (id == null) id=UUID.randomUUID(); if (currentVersion == null) currentVersion=1; }
    public UUID getId(){return id;} public void setId(UUID v){id=v;}
    public UUID getOrganizationId(){return organizationId;} public void setOrganizationId(UUID v){organizationId=v;}
    public UUID getBranchId(){return branchId;} public void setBranchId(UUID v){branchId=v;}
    public String getCode(){return code;} public void setCode(String v){code=v;}
    public Integer getCurrentVersion(){return currentVersion;} public void setCurrentVersion(Integer v){currentVersion=v;}
    public String getCatalogStatus(){return catalogStatus;} public void setCatalogStatus(String v){catalogStatus=v;}
    public UUID getCreatedBy(){return createdBy;} public void setCreatedBy(UUID v){createdBy=v;}
    public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
    public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant v){updatedAt=v;}
}
