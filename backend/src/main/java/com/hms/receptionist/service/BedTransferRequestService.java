package com.hms.receptionist.service;

import com.hms.common.exception.BusinessRuleException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.common.security.AuthorizationService;
import com.hms.ipd.entity.BedAssignment;
import com.hms.ipd.repository.BedAssignmentRepository;
import com.hms.ipd.repository.BedRepository;
import com.hms.ipd.service.BedAssignmentService;
import com.hms.receptionist.dto.request.BedTransferRequestCreate;
import com.hms.receptionist.dto.response.BedTransferResponse;
import com.hms.receptionist.entity.BedTransferRequest;
import com.hms.receptionist.repository.BedTransferRequestRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class BedTransferRequestService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    private final BedTransferRequestRepository transferRequestRepository;
    private final BedAssignmentRepository bedAssignmentRepository;
    private final BedRepository bedRepository;
    private final BedAssignmentService bedAssignmentService;
    private final AuthorizationService authorizationService;

    public BedTransferRequestService(BedTransferRequestRepository transferRequestRepository,
                                     BedAssignmentRepository bedAssignmentRepository,
                                     BedRepository bedRepository,
                                     BedAssignmentService bedAssignmentService,
                                     AuthorizationService authorizationService) {
        this.transferRequestRepository = transferRequestRepository;
        this.bedAssignmentRepository = bedAssignmentRepository;
        this.bedRepository = bedRepository;
        this.bedAssignmentService = bedAssignmentService;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<BedTransferResponse> list(String status, int page, int size) {
        authorizationService.requirePermission("RECEP_BED_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        Page<BedTransferRequest> result;
        if (status != null && !status.isBlank()) {
            result = transferRequestRepository.findByOrganizationIdAndBranchIdAndStatus(
                    orgId, branchId, status, PageRequest.of(page, size));
        } else {
            result = transferRequestRepository.findByOrganizationIdAndBranchId(
                    orgId, branchId, PageRequest.of(page, size));
        }
        return PageResponse.from(result, this::toResponse);
    }

    @Transactional(readOnly = true)
    public BedTransferResponse get(UUID id) {
        authorizationService.requirePermission("RECEP_BED_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        BedTransferRequest request = transferRequestRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("TRANSFER_REQUEST_NOT_FOUND", "Transfer request not found"));
        return toResponse(request);
    }

    @Transactional
    public BedTransferResponse create(BedTransferRequestCreate request) {
        authorizationService.requirePermission("RECEP_BED_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        BedAssignment activeAssignment = bedAssignmentRepository
                .findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(
                        request.getAdmissionId(), "ACTIVE")
                .orElseThrow(() -> new BusinessRuleException("NO_ACTIVE_BED",
                        "No active bed assignment found for this admission"));

        if (activeAssignment.getBedId().equals(request.getToBedId())) {
            throw new BusinessRuleException("SAME_BED", "Cannot transfer to the same bed");
        }

        Instant now = Instant.now();
        BedTransferRequest entity = new BedTransferRequest();
        entity.setId(UUID.randomUUID());
        entity.setOrganizationId(orgId);
        entity.setBranchId(branchId);
        entity.setAdmissionId(request.getAdmissionId());
        entity.setFromBedId(activeAssignment.getBedId());
        entity.setToBedId(request.getToBedId());
        entity.setTransferReason(request.getReason());
        entity.setStatus(STATUS_PENDING);
        entity.setRequestedBy(authorizationService.currentUserId());
        entity.setRequestedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        BedTransferRequest saved = transferRequestRepository.save(entity);
        return toResponse(saved);
    }

    @Transactional
    public BedTransferResponse approve(UUID id) {
        authorizationService.requirePermission("IPD_BED_TRANSFER");
        UUID orgId = authorizationService.requireOrganizationId();

        BedTransferRequest request = transferRequestRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("TRANSFER_REQUEST_NOT_FOUND", "Transfer request not found"));

        if (!STATUS_PENDING.equals(request.getStatus())) {
            throw new BusinessRuleException("INVALID_TRANSITION", "Only pending transfers can be approved");
        }

        var bedRequest = new com.hms.ipd.dto.request.BedAssignmentRequest(request.getToBedId(), "Bed transfer");
        bedAssignmentService.transferBed(request.getAdmissionId(), bedRequest);

        request.setStatus(STATUS_APPROVED);
        request.setApprovedBy(authorizationService.currentUserId());
        request.setApprovedAt(Instant.now());
        request.setUpdatedAt(Instant.now());
        BedTransferRequest saved = transferRequestRepository.save(request);
        return toResponse(saved);
    }

    @Transactional
    public BedTransferResponse reject(UUID id, String reason) {
        authorizationService.requirePermission("IPD_BED_TRANSFER");
        UUID orgId = authorizationService.requireOrganizationId();

        BedTransferRequest request = transferRequestRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("TRANSFER_REQUEST_NOT_FOUND", "Transfer request not found"));

        if (!STATUS_PENDING.equals(request.getStatus())) {
            throw new BusinessRuleException("INVALID_TRANSITION", "Only pending transfers can be rejected");
        }

        request.setStatus(STATUS_REJECTED);
        request.setRejectedBy(authorizationService.currentUserId());
        request.setRejectedAt(Instant.now());
        request.setRejectionReason(reason);
        request.setUpdatedAt(Instant.now());
        BedTransferRequest saved = transferRequestRepository.save(request);
        return toResponse(saved);
    }

    private BedTransferResponse toResponse(BedTransferRequest entity) {
        BedTransferResponse r = new BedTransferResponse();
        r.setId(entity.getId());
        r.setOrganizationId(entity.getOrganizationId());
        r.setBranchId(entity.getBranchId());
        r.setAdmissionId(entity.getAdmissionId());
        r.setFromBedId(entity.getFromBedId());
        r.setToBedId(entity.getToBedId());
        r.setTransferReason(entity.getTransferReason());
        r.setStatus(entity.getStatus());
        r.setRequestedBy(entity.getRequestedBy());
        r.setRequestedAt(entity.getRequestedAt());
        r.setApprovedBy(entity.getApprovedBy());
        r.setApprovedAt(entity.getApprovedAt());
        r.setRejectedBy(entity.getRejectedBy());
        r.setRejectedAt(entity.getRejectedAt());
        r.setRejectionReason(entity.getRejectionReason());
        r.setCreatedAt(entity.getCreatedAt());
        r.setUpdatedAt(entity.getUpdatedAt());
        return r;
    }
}
