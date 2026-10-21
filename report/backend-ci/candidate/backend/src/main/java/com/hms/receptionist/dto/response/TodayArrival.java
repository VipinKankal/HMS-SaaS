package com.hms.modules.receptionist.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public class TodayArrival {

    private UUID appointmentId;
    private UUID patientId;
    private String patientName;
    private String uhid;
    private String doctorName;
    private LocalDateTime appointmentTime;
    private String status;
    private Integer token;

    public UUID getAppointmentId() { return appointmentId; }
    public void setAppointmentId(UUID appointmentId) { this.appointmentId = appointmentId; }
    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }
    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }
    public String getUhid() { return uhid; }
    public void setUhid(String uhid) { this.uhid = uhid; }
    public String getDoctorName() { return doctorName; }
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }
    public LocalDateTime getAppointmentTime() { return appointmentTime; }
    public void setAppointmentTime(LocalDateTime appointmentTime) { this.appointmentTime = appointmentTime; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getToken() { return token; }
    public void setToken(Integer token) { this.token = token; }
}
