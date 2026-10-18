package com.hms.receptionist.service;

import com.hms.common.exception.BusinessRuleException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.security.AuthorizationService;
import com.hms.receptionist.dto.request.ShiftHandoverCreateRequest;
import com.hms.receptionist.dto.response.ShiftHandoverResponse;
import com.hms.receptionist.entity.ReceptionistTask;
import com.hms.receptionist.entity.ShiftHandover;
import com.hms.receptionist.repository.ReceptionistTaskRepository;
import com.hms.receptionist.repository.ShiftHandoverRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class ShiftHandoverService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_SUBMITTED = "SUBMITTED";
    public static final String STATUS_ACKNOWLEDGED = "ACKNOWLEDGED";

    private final ShiftHandoverRepository handoverRepository;
    private final ReceptionistTaskRepository taskRepository;
    private final AuthorizationService authorizationService;

    public ShiftHandoverService(ShiftHandoverRepository handoverRepository,
                                ReceptionistTaskRepository taskRepository,
                                AuthorizationService authorizationService) {
        this.handoverRepository = handoverRepository;
        this.taskRepository = taskRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public List<ShiftHandoverResponse> listForDate(LocalDate date) {
        authorizationService.requirePermission("RECEP_HANDOVER_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        return handoverRepository.findByOrganizationIdAndBranchIdAndShiftDate(orgId, branchId, date)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ShiftHandoverResponse get(UUID id) {
        authorizationService.requirePermission("RECEP_HANDOVER_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        ShiftHandover handover = handoverRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("HANDOVER_NOT_FOUND", "Handover not found"));
        return toResponse(handover);
    }

    @Transactional
    public ShiftHandoverResponse create(ShiftHandoverCreateRequest request) {
        authorizationService.requirePermission("RECEP_HANDOVER_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        long openItems = taskRepository.findByOrganizationIdAndBranchIdAndStatus(
                orgId, branchId, ReceptionistTaskService.STATUS_PENDING,
                PageRequest.of(0, 500)
        ).getTotalElements();

        Instant now = Instant.now();
        ShiftHandover entity = new ShiftHandover();
        entity.setId(UUID.randomUUID());
        entity.setOrganizationId(orgId);
        entity.setBranchId(branchId);
        entity.setShiftDate(request.getShiftDate());
        entity.setHandedOverBy(authorizationService.currentUserId());
        entity.setHandedOverTo(request.getHandedOverTo());
        entity.setNotes(request.getNotes());
        entity.setOpenItemsCount((int) openItems);
        entity.setStatus(STATUS_PENDING);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        ShiftHandover saved = handoverRepository.save(entity);
        return toResponse(saved);
    }

    @Transactional
    public ShiftHandoverResponse submit(UUID id) {
        authorizationService.requirePermission("RECEP_HANDOVER_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();

        ShiftHandover handover = handoverRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("HANDOVER_NOT_FOUND", "Handover not found"));

        if (!STATUS_PENDING.equals(handover.getStatus())) {
            throw new BusinessRuleException("INVALID_TRANSITION", "Only pending handovers can be submitted");
        }

        handover.setStatus(STATUS_SUBMITTED);
        handover.setSubmittedAt(Instant.now());
        handover.setUpdatedAt(Instant.now());
        ShiftHandover saved = handoverRepository.save(handover);
        return toResponse(saved);
    }

    @Transactional
    public ShiftHandoverResponse acknowledge(UUID id) {
        authorizationService.requirePermission("RECEP_HANDOVER_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();

        ShiftHandover handover = handoverRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("HANDOVER_NOT_FOUND", "Handover not found"));

        if (!STATUS_SUBMITTED.equals(handover.getStatus())) {
            throw new BusinessRuleException("INVALID_TRANSITION", "Only submitted handovers can be acknowledged");
        }

        handover.setStatus(STATUS_ACKNOWLEDGED);
        handover.setAcknowledgedAt(Instant.now());
        handover.setAcknowledgedBy(authorizationService.currentUserId());
        handover.setUpdatedAt(Instant.now());
        ShiftHandover saved = handoverRepository.save(handover);
        return toResponse(saved);
    }

    private ShiftHandoverResponse toResponse(ShiftHandover entity) {
        ShiftHandoverResponse r = new ShiftHandoverResponse();
        r.setId(entity.getId());
        r.setOrganizationId(entity.getOrganizationId());
        r.setBranchId(entity.getBranchId());
        r.setShiftDate(entity.getShiftDate());
        r.setHandedOverBy(entity.getHandedOverBy());
        r.setHandedOverTo(entity.getHandedOverTo());
        r.setNotes(entity.getNotes());
        r.setOpenItemsCount(entity.getOpenItemsCount());
        r.setStatus(entity.getStatus());
        r.setSubmittedAt(entity.getSubmittedAt());
        r.setAcknowledgedAt(entity.getAcknowledgedAt());
        r.setAcknowledgedBy(entity.getAcknowledgedBy());
        r.setCreatedAt(entity.getCreatedAt());
        r.setUpdatedAt(entity.getUpdatedAt());
        return r;
    }
}
