package com.hms.modules.receptionist.dto.response;

import java.util.List;
import java.util.UUID;

public class DailyWorklistResponse {

    private UUID organizationId;
    private UUID branchId;
    private List<WorklistItemResponse> arrivals;
    private List<WorklistItemResponse> pendingCheckIns;
    private List<WorklistItemResponse> pendingAppointments;
    private List<WorklistItemResponse> pendingAdmissions;
    private List<WorklistItemResponse> pendingDischarges;
    private List<WorklistItemResponse> pendingPayments;
    private List<WorklistItemResponse> transferRequests;
    private List<WorklistItemResponse> receptionistTasks;
    private List<WorklistItemResponse> handoverReminders;

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public List<WorklistItemResponse> getArrivals() { return arrivals; }
    public void setArrivals(List<WorklistItemResponse> arrivals) { this.arrivals = arrivals; }
    public List<WorklistItemResponse> getPendingCheckIns() { return pendingCheckIns; }
    public void setPendingCheckIns(List<WorklistItemResponse> pendingCheckIns) { this.pendingCheckIns = pendingCheckIns; }
    public List<WorklistItemResponse> getPendingAppointments() { return pendingAppointments; }
    public void setPendingAppointments(List<WorklistItemResponse> pendingAppointments) { this.pendingAppointments = pendingAppointments; }
    public List<WorklistItemResponse> getPendingAdmissions() { return pendingAdmissions; }
    public void setPendingAdmissions(List<WorklistItemResponse> pendingAdmissions) { this.pendingAdmissions = pendingAdmissions; }
    public List<WorklistItemResponse> getPendingDischarges() { return pendingDischarges; }
    public void setPendingDischarges(List<WorklistItemResponse> pendingDischarges) { this.pendingDischarges = pendingDischarges; }
    public List<WorklistItemResponse> getPendingPayments() { return pendingPayments; }
    public void setPendingPayments(List<WorklistItemResponse> pendingPayments) { this.pendingPayments = pendingPayments; }
    public List<WorklistItemResponse> getTransferRequests() { return transferRequests; }
    public void setTransferRequests(List<WorklistItemResponse> transferRequests) { this.transferRequests = transferRequests; }
    public List<WorklistItemResponse> getReceptionistTasks() { return receptionistTasks; }
    public void setReceptionistTasks(List<WorklistItemResponse> receptionistTasks) { this.receptionistTasks = receptionistTasks; }
    public List<WorklistItemResponse> getHandoverReminders() { return handoverReminders; }
    public void setHandoverReminders(List<WorklistItemResponse> handoverReminders) { this.handoverReminders = handoverReminders; }
}
