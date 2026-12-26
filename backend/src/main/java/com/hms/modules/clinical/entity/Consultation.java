package com.hms.modules.clinical.entity;

import jakarta.persistence.Column;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "consultations")
public class Consultation {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "opd_visit_id", nullable = true, columnDefinition = "UUID")
    private UUID opdVisitId;

    @Column(name = "doctor_id", nullable = true, columnDefinition = "UUID")
    private UUID doctorId;

    @Column(name = "chief_complaint", nullable = true, columnDefinition = "TEXT")
    private String chiefComplaint;

    @Column(name = "history_of_present_illness", nullable = true, columnDefinition = "TEXT")
    private String historyOfPresentIllness;

    @Column(name = "examination_notes", nullable = true, columnDefinition = "TEXT")
    private String examinationNotes;

    @Column(name = "assessment", nullable = true, columnDefinition = "TEXT")
    private String assessment;

    @Column(name = "plan", nullable = true, columnDefinition = "TEXT")
    private String plan;

    @Column(name = "follow_up_required", nullable = false)
    private boolean followUpRequired;

    @Column(name = "follow_up_date")
    private LocalDate followUpDate;

    @Column(name = "follow_up_time")
    private LocalTime followUpTime;

    @OneToMany(mappedBy = "consultation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC, id ASC")
    private List<ConsultationInvestigation> investigations = new ArrayList<>();

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "completed_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant completedAt;

    @Column(name = "applied_follow_up_validity_days")
    private Integer appliedFollowUpValidityDays;

    @Column(name = "follow_up_eligible_until")
    private LocalDate followUpEligibleUntil;

    @Column(name = "amended_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant amendedAt;

    /** Links an amendment correction to the original completed consultation. Set during amend. */
    @Column(name = "previous_consultation_id", nullable = true, columnDefinition = "UUID")
    private UUID previousConsultationId;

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

    public Consultation() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOpdVisitId() { return opdVisitId; }
    public void setOpdVisitId(UUID opdVisitId) { this.opdVisitId = opdVisitId; }

    public UUID getDoctorId() { return doctorId; }
    public void setDoctorId(UUID doctorId) { this.doctorId = doctorId; }

    public String getChiefComplaint() { return chiefComplaint; }
    public void setChiefComplaint(String chiefComplaint) { this.chiefComplaint = chiefComplaint; }

    public String getHistoryOfPresentIllness() { return historyOfPresentIllness; }
    public void setHistoryOfPresentIllness(String historyOfPresentIllness) { this.historyOfPresentIllness = historyOfPresentIllness; }

    public String getExaminationNotes() { return examinationNotes; }
    public void setExaminationNotes(String examinationNotes) { this.examinationNotes = examinationNotes; }

    public String getAssessment() { return assessment; }
    public void setAssessment(String assessment) { this.assessment = assessment; }

    public String getPlan() { return plan; }
    public void setPlan(String plan) { this.plan = plan; }

    public boolean isFollowUpRequired() { return followUpRequired; }
    public void setFollowUpRequired(boolean followUpRequired) { this.followUpRequired = followUpRequired; }
    public LocalDate getFollowUpDate() { return followUpDate; }
    public void setFollowUpDate(LocalDate followUpDate) { this.followUpDate = followUpDate; }
    public LocalTime getFollowUpTime() { return followUpTime; }
    public void setFollowUpTime(LocalTime followUpTime) { this.followUpTime = followUpTime; }

    public List<ConsultationInvestigation> getInvestigations() { return investigations; }
    public void setInvestigations(List<ConsultationInvestigation> investigations) {
        this.investigations.clear();
        if (investigations != null) {
            investigations.forEach(item -> {
                item.setConsultation(this);
                this.investigations.add(item);
            });
        }
    }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }

    public Integer getAppliedFollowUpValidityDays() { return appliedFollowUpValidityDays; }
    public void setAppliedFollowUpValidityDays(Integer appliedFollowUpValidityDays) { this.appliedFollowUpValidityDays = appliedFollowUpValidityDays; }

    public LocalDate getFollowUpEligibleUntil() { return followUpEligibleUntil; }
    public void setFollowUpEligibleUntil(LocalDate followUpEligibleUntil) { this.followUpEligibleUntil = followUpEligibleUntil; }

    public Instant getAmendedAt() { return amendedAt; }
    public void setAmendedAt(Instant amendedAt) { this.amendedAt = amendedAt; }

    public UUID getPreviousConsultationId() { return previousConsultationId; }
    public void setPreviousConsultationId(UUID previousConsultationId) { this.previousConsultationId = previousConsultationId; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}