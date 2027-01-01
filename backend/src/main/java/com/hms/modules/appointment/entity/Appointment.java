package com.hms.modules.appointment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;
import java.time.LocalDate;
import java.math.BigDecimal;

@Entity
@Table(name = "appointments")
public class Appointment {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "patient_id", nullable = true, columnDefinition = "UUID")
    private UUID patientId;

    @Column(name = "doctor_id", nullable = true, columnDefinition = "UUID")
    private UUID doctorId;

    @Column(name = "department_id", nullable = true, columnDefinition = "UUID")
    private UUID departmentId;

    @Column(name = "appointment_type_id", nullable = true, columnDefinition = "UUID")
    private UUID appointmentTypeId;

    @Column(name = "appointment_number", nullable = true, columnDefinition = "VARCHAR(100)")
    private String appointmentNumber;

    @Column(name = "scheduled_start_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant scheduledStartAt;

    @Column(name = "scheduled_end_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant scheduledEndAt;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "reason", nullable = true, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "consultation_mode", nullable = true, columnDefinition = "VARCHAR(40)")
    private String consultationMode;

    @Column(name = "notes", nullable = true, columnDefinition = "TEXT")
    private String notes;

    @Column(name = "consultation_fee_version_id", columnDefinition = "UUID")
    private UUID consultationFeeVersionId;

    @Column(name = "consultation_fee_type", columnDefinition = "VARCHAR(20)")
    private String consultationFeeType;

    @Column(name = "consultation_fee_snapshot", precision = 19, scale = 4)
    private BigDecimal consultationFee;

    @Column(name = "consultation_currency", columnDefinition = "CHAR(3)")
    private String consultationCurrency;

    @Column(name = "follow_up_validity_days_snapshot")
    private Integer followUpValidityDaysSnapshot;

    @Column(name = "follow_up_eligible_until")
    private LocalDate followUpEligibleUntil;

    @Column(name = "booked_by", nullable = true, columnDefinition = "UUID")
    private UUID bookedBy;

    @Column(name = "booked_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant bookedAt;

    @Column(name = "checked_in_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant checkedInAt;

    @Column(name = "auto_checked_in", nullable = false)
    private boolean autoCheckedIn;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public Appointment() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }

    public UUID getDoctorId() { return doctorId; }
    public void setDoctorId(UUID doctorId) { this.doctorId = doctorId; }

    public UUID getDepartmentId() { return departmentId; }
    public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }

    public UUID getAppointmentTypeId() { return appointmentTypeId; }
    public void setAppointmentTypeId(UUID appointmentTypeId) { this.appointmentTypeId = appointmentTypeId; }

    public String getAppointmentNumber() { return appointmentNumber; }
    public void setAppointmentNumber(String appointmentNumber) { this.appointmentNumber = appointmentNumber; }

    public Instant getScheduledStartAt() { return scheduledStartAt; }
    public void setScheduledStartAt(Instant scheduledStartAt) { this.scheduledStartAt = scheduledStartAt; }

    public Instant getScheduledEndAt() { return scheduledEndAt; }
    public void setScheduledEndAt(Instant scheduledEndAt) { this.scheduledEndAt = scheduledEndAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getConsultationMode() { return consultationMode; }
    public void setConsultationMode(String consultationMode) { this.consultationMode = consultationMode; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public UUID getConsultationFeeVersionId() { return consultationFeeVersionId; }
    public void setConsultationFeeVersionId(UUID consultationFeeVersionId) { this.consultationFeeVersionId = consultationFeeVersionId; }

    public String getConsultationFeeType() { return consultationFeeType; }
    public void setConsultationFeeType(String consultationFeeType) { this.consultationFeeType = consultationFeeType; }

    public BigDecimal getConsultationFee() { return consultationFee; }
    public void setConsultationFee(BigDecimal consultationFee) { this.consultationFee = consultationFee; }

    public String getConsultationCurrency() { return consultationCurrency; }
    public void setConsultationCurrency(String consultationCurrency) { this.consultationCurrency = consultationCurrency; }

    public Integer getFollowUpValidityDaysSnapshot() { return followUpValidityDaysSnapshot; }
    public void setFollowUpValidityDaysSnapshot(Integer followUpValidityDaysSnapshot) { this.followUpValidityDaysSnapshot = followUpValidityDaysSnapshot; }

    public LocalDate getFollowUpEligibleUntil() { return followUpEligibleUntil; }
    public void setFollowUpEligibleUntil(LocalDate followUpEligibleUntil) { this.followUpEligibleUntil = followUpEligibleUntil; }

    public UUID getBookedBy() { return bookedBy; }
    public void setBookedBy(UUID bookedBy) { this.bookedBy = bookedBy; }

    public Instant getBookedAt() { return bookedAt; }
    public void setBookedAt(Instant bookedAt) { this.bookedAt = bookedAt; }

    public Instant getCheckedInAt() { return checkedInAt; }
    public void setCheckedInAt(Instant checkedInAt) { this.checkedInAt = checkedInAt; }

    public boolean isAutoCheckedIn() { return autoCheckedIn; }
    public void setAutoCheckedIn(boolean autoCheckedIn) { this.autoCheckedIn = autoCheckedIn; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}