package com.hms.modules.ipdpackage.dto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;
public record IpdPackageRequest(
 @NotBlank @Size(min=3,max=150) String name,
 @Size(max=50) @Pattern(regexp="[A-Za-z0-9_-]+") String code,
 @NotBlank @Size(max=50) String category,
 @NotNull UUID departmentId,
 @NotBlank @Size(max=2000) String description,
 @Size(max=100) String roomCategory,
 @Size(max=100) String bedCategory,
 @Positive Integer includedDays,
 @Size(max=100) String coverageStartRule,
 List<@Valid IncludedService> includedServices,
 String status
) {
 public record IncludedService(@NotBlank String serviceType,@NotNull UUID serviceId,@NotNull @Positive Integer quantity,@Size(max=1000) String coverageNotes){}
}
