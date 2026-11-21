package com.hms.modules.ipdpackage.dto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
public record IpdPackageResponse(UUID id,String code,String status,int currentVersion,String pricingStatus,
 String name,String category,UUID packageCategoryId,UUID departmentId,String departmentName,String description,String roomCategory,String bedCategory,
 Integer includedDays,String coverageStartRule,String accommodationNotes,String clinicalEligibilityNotes,
 String exclusions,String additionalChargesNotes,String internalNotes,List<ServiceItem> includedServices,
 UUID createdBy,Instant createdAt,Instant updatedAt) {
 public record ServiceItem(String serviceType,UUID serviceId,String serviceName,Integer quantity,String coverageNotes,Boolean active){}
}
