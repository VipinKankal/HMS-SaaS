package com.hms.roles.receptionist.dashboard.dto;

import com.hms.modules.receptionist.dto.response.TodayArrival;

import com.hms.modules.receptionist.dto.response.DoctorQueueSummary;

import java.util.List;
import java.util.UUID;

public class ReceptionistDashboardResponse {

    private UUID organizationId;
    private UUID branchId;
    private String branchName;

    private int todayAppointments;
    private int checkedInPatients;
    private int waitingPatients;
    private int pendingPayments;
    private int activeAdmissions;
    private int pendingAdmissionRequests;
    private int pendingDischargeClearances;
    private int availableBeds;
    private int pendingTasks;

    private DoctorQueueSummary currentConsulting;
    private List<DoctorQueueSummary> doctorQueues;

    private List<TodayArrival> todayArrivals;

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public String getBranchName() { return branchName; }
    public void setBranchName(String branchName) { this.branchName = branchName; }
    public int getTodayAppointments() { return todayAppointments; }
    public void setTodayAppointments(int todayAppointments) { this.todayAppointments = todayAppointments; }
    public int getCheckedInPatients() { return checkedInPatients; }
    public void setCheckedInPatients(int checkedInPatients) { this.checkedInPatients = checkedInPatients; }
    public int getWaitingPatients() { return waitingPatients; }
    public void setWaitingPatients(int waitingPatients) { this.waitingPatients = waitingPatients; }
    public int getPendingPayments() { return pendingPayments; }
    public void setPendingPayments(int pendingPayments) { this.pendingPayments = pendingPayments; }
    public int getActiveAdmissions() { return activeAdmissions; }
    public void setActiveAdmissions(int activeAdmissions) { this.activeAdmissions = activeAdmissions; }
    public int getPendingAdmissionRequests() { return pendingAdmissionRequests; }
    public void setPendingAdmissionRequests(int pendingAdmissionRequests) { this.pendingAdmissionRequests = pendingAdmissionRequests; }
    public int getPendingDischargeClearances() { return pendingDischargeClearances; }
    public void setPendingDischargeClearances(int pendingDischargeClearances) { this.pendingDischargeClearances = pendingDischargeClearances; }
    public int getAvailableBeds() { return availableBeds; }
    public void setAvailableBeds(int availableBeds) { this.availableBeds = availableBeds; }
    public int getPendingTasks() { return pendingTasks; }
    public void setPendingTasks(int pendingTasks) { this.pendingTasks = pendingTasks; }
    public DoctorQueueSummary getCurrentConsulting() { return currentConsulting; }
    public void setCurrentConsulting(DoctorQueueSummary currentConsulting) { this.currentConsulting = currentConsulting; }
    public List<DoctorQueueSummary> getDoctorQueues() { return doctorQueues; }
    public void setDoctorQueues(List<DoctorQueueSummary> doctorQueues) { this.doctorQueues = doctorQueues; }
    public List<TodayArrival> getTodayArrivals() { return todayArrivals; }
    public void setTodayArrivals(List<TodayArrival> todayArrivals) { this.todayArrivals = todayArrivals; }
}
