package com.hms.modules.receptionist.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public class VisitSummary {

    private UUID visitId;
    private String visitNumber;
    private LocalDateTime visitDate;
    private String doctorName;
    private String department;
    private String visitType;
    private Integer token;
    private String status;

    public UUID getVisitId() { return visitId; }
    public void setVisitId(UUID visitId) { this.visitId = visitId; }
    public String getVisitNumber() { return visitNumber; }
    public void setVisitNumber(String visitNumber) { this.visitNumber = visitNumber; }
    public LocalDateTime getVisitDate() { return visitDate; }
    public void setVisitDate(LocalDateTime visitDate) { this.visitDate = visitDate; }
    public String getDoctorName() { return doctorName; }
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getVisitType() { return visitType; }
    public void setVisitType(String visitType) { this.visitType = visitType; }
    public Integer getToken() { return token; }
    public void setToken(Integer token) { this.token = token; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
