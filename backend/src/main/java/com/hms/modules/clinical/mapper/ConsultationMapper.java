package com.hms.modules.clinical.mapper;

import com.hms.modules.clinical.dto.request.ConsultationRequest;
import com.hms.modules.clinical.dto.response.InvestigationItemResponse;
import com.hms.modules.clinical.dto.response.ConsultationResponse;
import com.hms.modules.clinical.entity.Consultation;
import com.hms.modules.clinical.entity.ConsultationInvestigation;

import java.time.Instant;
import java.util.UUID;

public final class ConsultationMapper {

    private ConsultationMapper() { }

    public static ConsultationResponse toResponse(Consultation entity) {
        return new ConsultationResponse(
                entity.getId(),
                entity.getOpdVisitId(),
                entity.getDoctorId(),
                entity.getChiefComplaint(),
                entity.getHistoryOfPresentIllness(),
                entity.getExaminationNotes(),
                entity.getAssessment(),
                entity.getPlan(),
                entity.getStatus(),
                entity.getCompletedAt(),
                entity.getAmendedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getInvestigations().stream()
                        .map(item -> new InvestigationItemResponse(
                                item.getId(), item.getName(), item.getModality(), item.getSource(),
                                item.getCatalogItemId(), item.getNotes(), item.isCatalogRequested(),
                                item.getCatalogRequestStatus(), item.getCreatedAt()))
                        .toList(),
                java.util.List.of(),
                entity.getPlan(),
                new com.hms.modules.clinical.dto.response.ConsultationFollowUpResponse(
                        entity.isFollowUpRequired(), entity.getFollowUpDate(), entity.getFollowUpTime()));
    }

    public static void apply(
            Consultation entity, ConsultationRequest request, UUID organizationId, UUID branchId) {
        entity.setDoctorId(request.doctorId());
        entity.setChiefComplaint(request.chiefComplaint());
        entity.setHistoryOfPresentIllness(request.historyOfPresentIllness());
        entity.setExaminationNotes(request.examinationNotes());
        entity.setAssessment(request.assessment());
        entity.setPlan(request.advice() == null ? request.plan() : request.advice());
        entity.setStatus(request.status());
        if (request.followUp() != null) {
            entity.setFollowUpRequired(request.followUp().required());
            entity.setFollowUpDate(request.followUp().required() ? request.followUp().date() : null);
            entity.setFollowUpTime(request.followUp().required() ? request.followUp().time() : null);
        }
        if (request.investigations() != null) {
            entity.setInvestigations(request.investigations().stream().map(requestItem -> {
                ConsultationInvestigation item = new ConsultationInvestigation();
                item.setOrganizationId(organizationId);
                item.setBranchId(branchId);
                item.setName(requestItem.name().trim());
                item.setModality(requestItem.modality());
                item.setSource(requestItem.source());
                item.setCatalogItemId(requestItem.catalogItemId());
                item.setNotes(requestItem.notes());
                item.setCatalogRequested(requestItem.catalogRequested());
                item.setCatalogRequestStatus(requestItem.catalogRequested() ? "PENDING" : "NONE");
                item.setCreatedAt(Instant.now());
                return item;
            }).toList());
        }
    }
}