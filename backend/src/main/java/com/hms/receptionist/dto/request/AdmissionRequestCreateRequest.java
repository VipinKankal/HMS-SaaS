package com.hms.receptionist.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class AdmissionRequestCreateRequest {

    @NotNull
    private UUID patientId;

    @NotNull
    private UUID doctorId;

    @NotNull
    private UUID doctorAdviceId;

    private UUID admittingDoctorId;
    private UUID admissionTypeId;
    private UUID preferredWardId;
    private UUID preferredBedId;

    @Size(max = 200)
    private String attendantName;

    @Size(max = 50)
    private String attendantPhone;

    @Size(max = 100)
    private String attendantRelationship;

    @Size(max = 200)
    private String emergencyContactName;

    @Size(max = 50)
    private String emergencyContactPhone;

    private UUID consentDocumentId;

    @Size(max = 2000)
    private String reason;

    private String priority = "NORMAL";

    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }
    public UUID getDoctorId() { return doctorId; }
    public void setDoctorId(UUID doctorId) { this.doctorId = doctorId; }
    public UUID getDoctorAdviceId() { return doctorAdviceId; }
    public void setDoctorAdviceId(UUID doctorAdviceId) { this.doctorAdviceId = doctorAdviceId; }
    public UUID getAdmittingDoctorId() { return admittingDoctorId; }
    public void setAdmittingDoctorId(UUID admittingDoctorId) { this.admittingDoctorId = admittingDoctorId; }
    public UUID getAdmissionTypeId() { return admissionTypeId; }
    public void setAdmissionTypeId(UUID admissionTypeId) { this.admissionTypeId = admissionTypeId; }
    public UUID getPreferredWardId() { return preferredWardId; }
    public void setPreferredWardId(UUID preferredWardId) { this.preferredWardId = preferredWardId; }
    public UUID getPreferredBedId() { return preferredBedId; }
    public void setPreferredBedId(UUID preferredBedId) { this.preferredBedId = preferredBedId; }
    public String getAttendantName() { return attendantName; }
    public void setAttendantName(String attendantName) { this.attendantName = attendantName; }
    public String getAttendantPhone() { return attendantPhone; }
    public void setAttendantPhone(String attendantPhone) { this.attendantPhone = attendantPhone; }
    public String getAttendantRelationship() { return attendantRelationship; }
    public void setAttendantRelationship(String attendantRelationship) { this.attendantRelationship = attendantRelationship; }
    public String getEmergencyContactName() { return emergencyContactName; }
    public void setEmergencyContactName(String emergencyContactName) { this.emergencyContactName = emergencyContactName; }
    public String getEmergencyContactPhone() { return emergencyContactPhone; }
    public void setEmergencyContactPhone(String emergencyContactPhone) { this.emergencyContactPhone = emergencyContactPhone; }
    public UUID getConsentDocumentId() { return consentDocumentId; }
    public void setConsentDocumentId(UUID consentDocumentId) { this.consentDocumentId = consentDocumentId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
}
