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
    @Column(name="room_category", nullable=false, length=100) private String roomCategory;
    @Column(name="bed_category", length=100) private String bedCategory;
    @Column(name="included_days", nullable=false) private Integer includedDays;
    @Column(name="coverage_start_rule", nullable=false, length=100) private String coverageStartRule;
    @Column(name="accommodation_notes", length=2000) private String accommodationNotes;
    @Column(name="clinical_eligibility_notes", length=2000) private String clinicalEligibilityNotes;
    @Column(nullable=false, columnDefinition="text") private String exclusions="";
    @Column(name="additional_charges_notes", length=2000) private String additionalChargesNotes;
    @Column(name="internal_notes", length=2000) private String internalNotes;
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
    public String getAccommodationNotes(){return accommodationNotes;} public void setAccommodationNotes(String v){accommodationNotes=v;}
    public String getClinicalEligibilityNotes(){return clinicalEligibilityNotes;} public void setClinicalEligibilityNotes(String v){clinicalEligibilityNotes=v;}
    public String getExclusions(){return exclusions;} public void setExclusions(String v){exclusions=v;}
    public String getAdditionalChargesNotes(){return additionalChargesNotes;} public void setAdditionalChargesNotes(String v){additionalChargesNotes=v;}
    public String getInternalNotes(){return internalNotes;} public void setInternalNotes(String v){internalNotes=v;}
    public UUID getCreatedBy(){return createdBy;} public void setCreatedBy(UUID v){createdBy=v;}
    public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
}
