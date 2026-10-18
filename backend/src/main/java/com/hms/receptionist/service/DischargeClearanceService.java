package com.hms.receptionist.service;

import com.hms.common.exception.BusinessRuleException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.security.AuthorizationService;
import com.hms.receptionist.entity.DischargeClearance;
import com.hms.receptionist.repository.DischargeClearanceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class DischargeClearanceService {

    public static final String TYPE_MEDICAL = "MEDICAL";
    public static final String TYPE_BILLING = "BILLING";
    public static final String TYPE_DOCUMENT_HANDOVER = "DOCUMENT_HANDOVER";
    public static final String TYPE_ADMINISTRATIVE = "ADMINISTRATIVE";

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_CLEARED = "CLEARED";
    public static final String STATUS_REJECTED = "REJECTED";

    private static final List<String> ALL_TYPES = List.of(
            TYPE_MEDICAL, TYPE_BILLING, TYPE_DOCUMENT_HANDOVER, TYPE_ADMINISTRATIVE);

    private final DischargeClearanceRepository clearanceRepository;
    private final AuthorizationService authorizationService;

    public DischargeClearanceService(DischargeClearanceRepository clearanceRepository,
                                     AuthorizationService authorizationService) {
        this.clearanceRepository = clearanceRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public List<DischargeClearance> listForAdmission(UUID admissionId) {
        authorizationService.requirePermission("RECEP_DISCHARGE_VIEW");
        return clearanceRepository.findByAdmissionId(admissionId);
    }

    @Transactional(readOnly = true)
    public List<DischargeClearance> listPending(UUID admissionId) {
        authorizationService.requirePermission("RECEP_DISCHARGE_VIEW");
        return clearanceRepository.findByAdmissionId(admissionId).stream()
                .filter(c -> STATUS_PENDING.equals(c.getStatus()))
                .toList();
    }

    @Transactional
    public DischargeClearance clear(UUID admissionId, String clearanceType, String notes) {
        requireClearanceAuthority(clearanceType);
        UUID orgId = authorizationService.requireOrganizationId();

        if (!ALL_TYPES.contains(clearanceType)) {
            throw new BusinessRuleException("INVALID_CLEARANCE_TYPE",
                    "Unknown clearance type: " + clearanceType);
        }

        DischargeClearance clearance = clearanceRepository
                .findByAdmissionIdAndClearanceType(admissionId, clearanceType)
                .orElseGet(() -> {
                    DischargeClearance c = new DischargeClearance();
                    c.setId(UUID.randomUUID());
                    c.setOrganizationId(orgId);
                    c.setBranchId(authorizationService.requireBranchId());
                    c.setAdmissionId(admissionId);
                    c.setClearanceType(clearanceType);
                    return c;
                });

        clearance.setStatus(STATUS_CLEARED);
        clearance.setClearedBy(authorizationService.currentUserId());
        clearance.setClearedAt(Instant.now());
        clearance.setNotes(notes);
        clearance.setUpdatedAt(Instant.now());
        clearance.setCreatedAt(clearance.getCreatedAt() != null ? clearance.getCreatedAt() : Instant.now());

        return clearanceRepository.save(clearance);
    }

    /**
     * Separation of duties is enforced at service level: a front-desk user can
     * complete only administrative/document handover work. Clinical and finance
     * clearances cannot be completed merely by possessing a view permission.
     */
    private void requireClearanceAuthority(String clearanceType) {
        if (TYPE_MEDICAL.equals(clearanceType)) {
            authorizationService.requireRole("DOCTOR");
            return;
        }
        if (TYPE_BILLING.equals(clearanceType)) {
            authorizationService.requirePermission("IPD_BILLING_CLEARANCE_APPROVE");
            return;
        }
        authorizationService.requirePermission("RECEP_DISCHARGE_VIEW");
    }

    @Transactional(readOnly = true)
    public boolean isAdmissionCleared(UUID admissionId) {
        authorizationService.requirePermission("RECEP_DISCHARGE_VIEW");
        List<DischargeClearance> clearances = clearanceRepository.findByAdmissionId(admissionId);
        if (clearances.size() < ALL_TYPES.size()) {
            return false;
        }
        return clearances.stream().allMatch(c -> STATUS_CLEARED.equals(c.getStatus()));
    }
}
