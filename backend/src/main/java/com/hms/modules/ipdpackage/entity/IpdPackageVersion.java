package com.hms.modules.ipdpackage.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="ipd_package_versions")
public class IpdPackageVersion {
    @Id private UUID id;
    @Column(name="package_id", nullable=false) private UUID packageId;
    @Column(name="version_number", nullable=false) private Integer versionNumber;
    @Column(nullable=false, length=150) private String name;
    @Column(nullable=false, length=50) private String category;
    @Column(name="package_category_id", nullable=false) private UUID packageCategoryId;
    @Column(name="department_id", nullable=false) private UUID departmentId;
    @Column(nullable=false, length=2000) private String description;
    @Column(name="room_category", length=100) private String roomCategory;
    @Column(name="bed_category", length=100) private String bedCategory;
    @Column(name="included_days") private Integer includedDays;
    @Column(name="coverage_start_rule", length=100) private String coverageStartRule;
    @Column(name="created_by", nullable=false) private UUID createdBy;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    @PrePersist void init(){if(id==null)id=UUID.randomUUID();}
    public UUID getId(){return id;} public void setId(UUID v){id=v;}
    public UUID getPackageId(){return packageId;} public void setPackageId(UUID v){packageId=v;}
    public Integer getVersionNumber(){return versionNumber;} public void setVersionNumber(Integer v){versionNumber=v;}
    public String getName(){return name;} public void setName(String v){name=v;}
    public String getCategory(){return category;} public void setCategory(String v){category=v;}
    public UUID getPackageCategoryId(){return packageCategoryId;} public void setPackageCategoryId(UUID v){packageCategoryId=v;}
    public UUID getDepartmentId(){return departmentId;} public void setDepartmentId(UUID v){departmentId=v;}
    public String getDescription(){return description;} public void setDescription(String v){description=v;}
    public String getRoomCategory(){return roomCategory;} public void setRoomCategory(String v){roomCategory=v;}
    public String getBedCategory(){return bedCategory;} public void setBedCategory(String v){bedCategory=v;}
    public Integer getIncludedDays(){return includedDays;} public void setIncludedDays(Integer v){includedDays=v;}
    public String getCoverageStartRule(){return coverageStartRule;} public void setCoverageStartRule(String v){coverageStartRule=v;}
    public UUID getCreatedBy(){return createdBy;} public void setCreatedBy(UUID v){createdBy=v;}
    public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
}
