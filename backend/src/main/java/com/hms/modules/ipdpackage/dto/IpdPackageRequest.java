package com.hms.modules.ipdpackage.dto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;
public record IpdPackageRequest(
 @NotBlank @Size(min=3,max=150) String name,
 @NotBlank @Size(max=50) @Pattern(regexp="[A-Za-z0-9_-]+") String code,
 @NotBlank @Size(max=50) String category,
 @NotNull UUID departmentId,
 @NotBlank @Size(max=2000) String description,
 @NotBlank @Size(max=100) String roomCategory,
 @Size(max=100) String bedCategory,
 @NotNull @Positive Integer includedDays,
 @NotBlank @Size(max=100) String coverageStartRule,
 @Size(max=2000) String accommodationNotes,
 @Size(max=2000) String clinicalEligibilityNotes,
 @Size(max=4000) String exclusions,
 @Size(max=2000) String additionalChargesNotes,
 @Size(max=2000) String internalNotes,
 @NotEmpty List<@Valid IncludedService> includedServices,
 String status
) {
 public record IncludedService(@NotBlank String serviceType,@NotNull UUID serviceId,@NotNull @Positive Integer quantity,@Size(max=1000) String coverageNotes){}
}
