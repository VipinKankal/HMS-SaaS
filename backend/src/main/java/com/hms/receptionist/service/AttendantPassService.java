package com.hms.receptionist.service;

import com.hms.common.exception.BusinessRuleException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.common.security.AuthorizationService;
import com.hms.ipd.entity.BedAssignment;
import com.hms.ipd.repository.BedAssignmentRepository;
import com.hms.opd.service.NumberingService;
import com.hms.receptionist.dto.request.AttendantPassCreateRequest;
import com.hms.receptionist.dto.response.AttendantPassResponse;
import com.hms.receptionist.entity.AttendantPass;
import com.hms.receptionist.repository.AttendantPassRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class AttendantPassService {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_REVOKED = "REVOKED";
    public static final String STATUS_EXPIRED = "EXPIRED";

    private final AttendantPassRepository passRepository;
    private final BedAssignmentRepository bedAssignmentRepository;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;

    public AttendantPassService(AttendantPassRepository passRepository,
                                BedAssignmentRepository bedAssignmentRepository,
                                NumberingService numberingService,
                                AuthorizationService authorizationService) {
        this.passRepository = passRepository;
        this.bedAssignmentRepository = bedAssignmentRepository;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AttendantPassResponse> list(UUID admissionId, int page, int size) {
        authorizationService.requirePermission("RECEP_ADMISSION_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();

        Page<AttendantPass> result;
        if (admissionId != null) {
            result = passRepository.findByAdmissionId(admissionId, PageRequest.of(page, size));
        } else {
            result = passRepository.findByOrganizationIdAndBranchId(
                    orgId, authorizationService.requireBranchId(), PageRequest.of(page, size));
        }
        return PageResponse.from(result, this::toResponse);
    }

    @Transactional(readOnly = true)
    public AttendantPassResponse get(UUID id) {
        authorizationService.requirePermission("RECEP_ADMISSION_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        AttendantPass pass = passRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("PASS_NOT_FOUND", "Attendant pass not found"));
        return toResponse(pass);
    }

    @Transactional
    public AttendantPassResponse issue(AttendantPassCreateRequest request) {
        authorizationService.requirePermission("RECEP_ADMISSION_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        BedAssignment activeAssignment = bedAssignmentRepository
                .findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(
                        request.getAdmissionId(), "ACTIVE")
                .orElseThrow(() -> new BusinessRuleException("NO_ACTIVE_ADMISSION",
                        "No active admission found for this admission ID"));

        long activePasses = passRepository.findByAdmissionId(request.getAdmissionId(),
                PageRequest.of(0, 100)).getContent().stream()
                .filter(p -> STATUS_ACTIVE.equals(p.getStatus())).count();
        if (activePasses >= 3) {
            throw new BusinessRuleException("PASS_LIMIT_EXCEEDED",
                    "Maximum 3 active passes allowed per admission");
        }

        Instant now = Instant.now();
        Instant expiry = request.getExpiresAt() != null
                ? request.getExpiresAt()
                : now.plus(7, ChronoUnit.DAYS);

        AttendantPass entity = new AttendantPass();
        entity.setId(UUID.randomUUID());
        entity.setOrganizationId(orgId);
        entity.setBranchId(branchId);
        entity.setAdmissionId(request.getAdmissionId());
        entity.setPatientId(activeAssignment.getAdmissionId());
        entity.setAttendantName(request.getAttendantName());
        entity.setAttendantPhone(request.getAttendantPhone());
        entity.setAttendantRelationship(request.getAttendantRelationship());
        entity.setPassNumber(numberingService.next("ATTENDANT_PASS", orgId, branchId, "PASS-"));
        entity.setStatus(STATUS_ACTIVE);
        entity.setIssuedAt(now);
        entity.setExpiresAt(expiry);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        AttendantPass saved = passRepository.save(entity);
        return toResponse(saved);
    }

    @Transactional
    public AttendantPassResponse revoke(UUID id, String reason) {
        authorizationService.requirePermission("RECEP_ADMISSION_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();

        AttendantPass pass = passRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("PASS_NOT_FOUND", "Attendant pass not found"));

        if (!STATUS_ACTIVE.equals(pass.getStatus())) {
            throw new BusinessRuleException("INVALID_STATUS", "Only active passes can be revoked");
        }

        pass.setStatus(STATUS_REVOKED);
        pass.setRevokedAt(Instant.now());
        pass.setRevokedBy(authorizationService.currentUserId());
        pass.setRevocationReason(reason);
        pass.setUpdatedAt(Instant.now());
        AttendantPass saved = passRepository.save(pass);
        return toResponse(saved);
    }

    private AttendantPassResponse toResponse(AttendantPass entity) {
        AttendantPassResponse r = new AttendantPassResponse();
        r.setId(entity.getId());
        r.setOrganizationId(entity.getOrganizationId());
        r.setBranchId(entity.getBranchId());
        r.setAdmissionId(entity.getAdmissionId());
        r.setPatientId(entity.getPatientId());
        r.setAttendantName(entity.getAttendantName());
        r.setAttendantPhone(entity.getAttendantPhone());
        r.setAttendantRelationship(entity.getAttendantRelationship());
        r.setPassNumber(entity.getPassNumber());
        r.setStatus(entity.getStatus());
        r.setIssuedAt(entity.getIssuedAt());
        r.setExpiresAt(entity.getExpiresAt());
        r.setRevokedAt(entity.getRevokedAt());
        r.setRevokedBy(entity.getRevokedBy());
        r.setRevocationReason(entity.getRevocationReason());
        r.setCreatedAt(entity.getCreatedAt());
        r.setUpdatedAt(entity.getUpdatedAt());
        return r;
    }
}
