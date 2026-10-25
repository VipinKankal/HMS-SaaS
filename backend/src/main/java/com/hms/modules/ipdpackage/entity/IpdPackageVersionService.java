package com.hms.modules.ipdpackage.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name="ipd_package_version_services")
public class IpdPackageVersionService {
    @Id private UUID id;
    @Column(name="package_version_id",nullable=false) private UUID packageVersionId;
    @Column(name="service_type",nullable=false,length=40) private String serviceType;
    @Column(name="service_id",nullable=false) private UUID serviceId;
    @Column(name="service_name",nullable=false,length=250) private String serviceName;
    @Column(nullable=false) private Integer quantity;
    @Column(name="coverage_notes",length=1000) private String coverageNotes;
    @Column(name="service_active",nullable=false) private Boolean serviceActive=true;
    @PrePersist void init(){if(id==null)id=UUID.randomUUID();}
    public UUID getId(){return id;} public void setId(UUID v){id=v;}
    public UUID getPackageVersionId(){return packageVersionId;} public void setPackageVersionId(UUID v){packageVersionId=v;}
    public String getServiceType(){return serviceType;} public void setServiceType(String v){serviceType=v;}
    public UUID getServiceId(){return serviceId;} public void setServiceId(UUID v){serviceId=v;}
    public String getServiceName(){return serviceName;} public void setServiceName(String v){serviceName=v;}
    public Integer getQuantity(){return quantity;} public void setQuantity(Integer v){quantity=v;}
    public String getCoverageNotes(){return coverageNotes;} public void setCoverageNotes(String v){coverageNotes=v;}
    public Boolean getServiceActive(){return serviceActive;} public void setServiceActive(Boolean v){serviceActive=v;}
}
