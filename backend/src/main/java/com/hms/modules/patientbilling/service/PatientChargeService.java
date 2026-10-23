package com.hms.modules.patientbilling.service;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.master.entity.ServiceMaster;
import com.hms.modules.master.repository.ServiceMasterRepository;
import com.hms.modules.patientbilling.dto.request.PatientChargeRequest;
import com.hms.modules.patientbilling.dto.response.PatientChargeResponse;
import com.hms.modules.patientbilling.entity.PatientCharge;
import com.hms.modules.patientbilling.mapper.PatientChargeMapper;
import com.hms.modules.patientbilling.repository.PatientChargeRepository;
@Service
public class PatientChargeService {

    private static final String NOT_FOUND_CODE = "PATIENT_CHARGE_NOT_FOUND";
    private static final String SERVICE_NOT_FOUND_CODE = "SERVICE_MASTER_NOT_FOUND";
    private static final String AUDIT_MODULE = "BILLING";
    private static final String AUDIT_ENTITY_TYPE = "PatientCharge";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final int DECIMAL_SCALE = 4;

    private final PatientChargeRepository repository;
    private final ServiceMasterRepository serviceMasterRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public PatientChargeService(PatientChargeRepository repository,
                                ServiceMasterRepository serviceMasterRepository,
                                AuthorizationService authorizationService,
                                AuditService auditService) {
        this.repository = repository;
        this.serviceMasterRepository = serviceMasterRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public PatientChargeResponse create(PatientChargeRequest request) {
        authorizationService.requirePermission("PATIENT_CHARGE_CREATE");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        ServiceMaster service = serviceMasterRepository.findById(request.serviceId()).orElseThrow(() ->
                new ResourceNotFoundException(SERVICE_NOT_FOUND_CODE, "Service master not found"));
        authorizationService.requireOrganizationMatch(service.getOrganizationId());

        PatientCharge entity = new PatientCharge();
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setPatientId(request.patientId());
        entity.setServiceId(request.serviceId());
        entity.setOpdVisitId(request.opdVisitId());
        entity.setAdmissionId(request.admissionId());
        entity.setQuantity(request.quantity());
        BigDecimal unitPrice = service.getDefaultPrice() == null ? BigDecimal.ZERO : service.getDefaultPrice();
        entity.setUnitPrice(unitPrice);
        entity.setGrossAmount(unitPrice.multiply(request.quantity()).setScale(DECIMAL_SCALE, RoundingMode.HALF_UP));
        entity.setStatus(STATUS_ACTIVE);
        entity.setCreatedBy(authorizationService.currentUserId());
        Instant now = Instant.now();
        entity.setChargeDate(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        PatientCharge saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PATIENT_CHARGE_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return PatientChargeMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientChargeResponse> list(UUID patientId, String status, int page, int size) {
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(PatientCharge::getChargeDate)));
        Page<PatientCharge> results = repository.search(patientId, status, branchId, pageRequest);
        return PageResponse.from(results, PatientChargeMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PatientChargeResponse get(UUID id) {
        PatientCharge charge = require(id);
        authorizationService.requireOrganizationMatch(charge.getOrganizationId());
        return PatientChargeMapper.toResponse(charge);
    }

    private PatientCharge require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Patient charge not found"));
    }
}
