package com.hms.modules.patient.dto.request;
import jakarta.validation.constraints.*;
import java.util.UUID;
public record PatientFamilyRelationshipRequest(@NotNull UUID relatedPatientId, @NotBlank @Pattern(regexp = "FATHER|MOTHER|SON|DAUGHTER|HUSBAND|WIFE|BROTHER|SISTER|GRANDFATHER|GRANDMOTHER|GRANDSON|GRANDDAUGHTER|GUARDIAN|OTHER") String relationshipType) {}
