package com.hms.modules.receptionist.dto.response;

import java.util.UUID;

public class DoctorQueueSummary {

    private UUID doctorId;
    private String doctorName;
    private String department;
    private String room;
    private String dutyStatus;
    private Integer currentToken;
    private String currentPatientName;
    private Integer nextToken;
    private String nextPatientName;
    private Integer waitingCount;
    private Integer estimatedWaitMinutes;

    public UUID getDoctorId() { return doctorId; }
    public void setDoctorId(UUID doctorId) { this.doctorId = doctorId; }
    public String getDoctorName() { return doctorName; }
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getRoom() { return room; }
    public void setRoom(String room) { this.room = room; }
    public String getDutyStatus() { return dutyStatus; }
    public void setDutyStatus(String dutyStatus) { this.dutyStatus = dutyStatus; }
    public Integer getCurrentToken() { return currentToken; }
    public void setCurrentToken(Integer currentToken) { this.currentToken = currentToken; }
    public String getCurrentPatientName() { return currentPatientName; }
    public void setCurrentPatientName(String currentPatientName) { this.currentPatientName = currentPatientName; }
    public Integer getNextToken() { return nextToken; }
    public void setNextToken(Integer nextToken) { this.nextToken = nextToken; }
    public String getNextPatientName() { return nextPatientName; }
    public void setNextPatientName(String nextPatientName) { this.nextPatientName = nextPatientName; }
    public Integer getWaitingCount() { return waitingCount; }
    public void setWaitingCount(Integer waitingCount) { this.waitingCount = waitingCount; }
    public Integer getEstimatedWaitMinutes() { return estimatedWaitMinutes; }
    public void setEstimatedWaitMinutes(Integer estimatedWaitMinutes) { this.estimatedWaitMinutes = estimatedWaitMinutes; }
}
