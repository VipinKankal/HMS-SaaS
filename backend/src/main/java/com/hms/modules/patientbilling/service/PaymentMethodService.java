package com.hms.modules.patientbilling.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.patientbilling.dto.request.PaymentMethodRequest;
import com.hms.modules.patientbilling.dto.response.PaymentMethodResponse;
import com.hms.modules.patientbilling.entity.PaymentMethod;
import com.hms.modules.patientbilling.mapper.PaymentMethodMapper;
import com.hms.modules.patientbilling.repository.PaymentMethodRepository;

@Service
public class PaymentMethodService {

    private static final String NOT_FOUND_CODE = "PAYMENT_METHOD_NOT_FOUND";
    private static final String DUPLICATE_CODE = "PAYMENT_METHOD_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "BILLING";
    private static final String AUDIT_ENTITY_TYPE = "PaymentMethod";
    private static final List<DefaultPaymentMethod> DEFAULT_METHODS = List.of(
            new DefaultPaymentMethod("Cash", "CASH"),
            new DefaultPaymentMethod("UPI", "UPI"),
            new DefaultPaymentMethod("Card", "CARD"),
            new DefaultPaymentMethod("Bank Transfer", "BANK_TRANSFER"));

    private final PaymentMethodRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public PaymentMethodService(PaymentMethodRepository repository,
            AuthorizationService authorizationService,
            AuditService auditService) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<PaymentMethodResponse> list(String status, int page, int size) {
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        UUID organizationId = authorizationService.hasRole("SUPER_ADMIN")
                ? null
                : authorizationService.requireOrganizationId();
        Page<PaymentMethod> results;
        if (authorizationService.hasRole("SUPER_ADMIN")) {
            results = status == null || status.isBlank()
                    ? repository.findAll(pageRequest)
                    : repository.findByStatus(status, pageRequest);
        } else {
            results = status == null || status.isBlank()
                    ? repository.findByOrganizationId(organizationId, pageRequest)
                    : repository.findByOrganizationIdAndStatus(organizationId, status, pageRequest);
        }
        return PageResponse.from(results, PaymentMethodMapper::toResponse);
    }

    @Transactional
    public void ensureDefaultMethods(UUID organizationId) {
        Instant now = Instant.now();
        List<PaymentMethod> missingMethods = new ArrayList<>();
        for (DefaultPaymentMethod defaultMethod : DEFAULT_METHODS) {
            if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, defaultMethod.code())) {
                continue;
            }
            PaymentMethod method = new PaymentMethod();
            method.setOrganizationId(organizationId);
            method.setName(defaultMethod.name());
            method.setCode(defaultMethod.code());
            method.setStatus(DEFAULT_STATUS);
            method.setCreatedAt(now);
            method.setUpdatedAt(now);
            missingMethods.add(method);
        }
        if (!missingMethods.isEmpty()) repository.saveAll(missingMethods);
    }

    private record DefaultPaymentMethod(String name, String code) { }

    @Transactional(readOnly = true)
    public PaymentMethodResponse get(UUID id) {
        PaymentMethod method = authorizationService.hasRole("SUPER_ADMIN")
                ? require(id)
                : repository.findByIdAndOrganizationId(id, authorizationService.requireOrganizationId())
                        .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Payment method not found"));
        return PaymentMethodMapper.toResponse(method);
    }

    @Transactional
    public PaymentMethodResponse create(PaymentMethodRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "A payment method with this code already exists");
        }
        PaymentMethod entity = new PaymentMethod();
        PaymentMethodMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        PaymentMethod saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PAYMENT_METHOD_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PaymentMethodMapper.toResponse(saved);
    }

    @Transactional
    public PaymentMethodResponse update(UUID id, PaymentMethodRequest request) {
        PaymentMethod entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(entity.getOrganizationId(), request.code(),
                id)) {
            throw new ConflictException(DUPLICATE_CODE, "A payment method with this code already exists");
        }
        PaymentMethodMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        PaymentMethod saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PAYMENT_METHOD_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PaymentMethodMapper.toResponse(saved);
    }

    @Transactional
    public PaymentMethodResponse delete(UUID id) {
        PaymentMethod entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        PaymentMethod saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PAYMENT_METHOD_DELETE", AUDIT_ENTITY_TYPE, saved.getId()));
        return PaymentMethodMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(PaymentMethod entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private PaymentMethod require(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Payment method not found"));
    }
}
