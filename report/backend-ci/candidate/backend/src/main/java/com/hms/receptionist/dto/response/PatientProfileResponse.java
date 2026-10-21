package com.hms.modules.receptionist.dto.response;

import java.util.List;
import java.util.UUID;

public class PatientProfileResponse {

    private UUID patientId;
    private String uhid;
    private String firstName;
    private String middleName;
    private String lastName;
    private String displayName;
    private String dateOfBirth;
    private Integer age;
    private String gender;
    private String bloodGroup;
    private String maritalStatus;
    private String mobile;
    private String email;
    private String status;
    private List<String> identityTypes;
    private List<VisitSummary> visits;
    private List<AdmissionSummary> admissions;
    private List<DocumentSummary> documents;

    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }
    public String getUhid() { return uhid; }
    public void setUhid(String uhid) { this.uhid = uhid; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getMiddleName() { return middleName; }
    public void setMiddleName(String middleName) { this.middleName = middleName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(String dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getBloodGroup() { return bloodGroup; }
    public void setBloodGroup(String bloodGroup) { this.bloodGroup = bloodGroup; }
    public String getMaritalStatus() { return maritalStatus; }
    public void setMaritalStatus(String maritalStatus) { this.maritalStatus = maritalStatus; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public List<String> getIdentityTypes() { return identityTypes; }
    public void setIdentityTypes(List<String> identityTypes) { this.identityTypes = identityTypes; }
    public List<VisitSummary> getVisits() { return visits; }
    public void setVisits(List<VisitSummary> visits) { this.visits = visits; }
    public List<AdmissionSummary> getAdmissions() { return admissions; }
    public void setAdmissions(List<AdmissionSummary> admissions) { this.admissions = admissions; }
    public List<DocumentSummary> getDocuments() { return documents; }
    public void setDocuments(List<DocumentSummary> documents) { this.documents = documents; }
}
