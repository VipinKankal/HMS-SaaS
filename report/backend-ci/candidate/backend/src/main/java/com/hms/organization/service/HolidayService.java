package com.hms.modules.organization.service;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.organization.dto.request.HolidayRequest;
import com.hms.modules.organization.dto.response.HolidayResponse;
import com.hms.modules.organization.entity.Holiday;
import com.hms.modules.organization.mapper.HolidayMapper;
import com.hms.modules.organization.repository.HolidayRepository;
import com.hms.modules.organization.repository.OrganizationRepository;
@Service
public class HolidayService {

    private static final String NOT_FOUND_CODE = "HOLIDAY_NOT_FOUND";
    private static final String ORGANIZATION_NOT_FOUND_CODE = "ORGANIZATION_NOT_FOUND";

    private final HolidayRepository repository;
    private final OrganizationRepository organizationRepository;
    private final com.hms.security.AuthorizationService authorization;

    public HolidayService(HolidayRepository repository, OrganizationRepository organizationRepository,
                          com.hms.security.AuthorizationService authorization) {
        this.repository = repository;
        this.organizationRepository = organizationRepository;
        this.authorization = authorization;
    }

    @Transactional(readOnly = true)
    public PageResponse<HolidayResponse> list(UUID organizationId, Integer year, int page, int size) {
        authorization.requirePermission("ORGANIZATION_VIEW");
        UUID scopedOrganization = authorization.requireOrganizationId();
        if (organizationId != null) authorization.requireOrganizationMatch(organizationId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(Holiday::getHolidayDate)));
        LocalDate start = year == null ? null : Year.of(year).atDay(1);
        LocalDate end = year == null ? null : Year.of(year).atMonth(12).atEndOfMonth();
        Page<Holiday> results = repository.search(scopedOrganization, authorization.requireBranchId(), start, end, pageable);
        return PageResponse.from(results, HolidayMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public HolidayResponse get(UUID id) {
        authorization.requirePermission("ORGANIZATION_VIEW");
        return HolidayMapper.toResponse(require(id));
    }

    @Transactional
    public HolidayResponse create(HolidayRequest request) {
        authorization.requirePermission("ORGANIZATION_UPDATE");
        requireScope(request.organizationId(), request.branchId());
        requireOrganization(request.organizationId());
        Holiday entity = new Holiday();
        HolidayMapper.apply(entity, request);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return HolidayMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public HolidayResponse update(UUID id, HolidayRequest request) {
        authorization.requirePermission("ORGANIZATION_UPDATE");
        Holiday entity = require(id);
        requireScope(request.organizationId(), request.branchId());
        requireOrganization(request.organizationId());
        HolidayMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return HolidayMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(UUID id) {
        authorization.requirePermission("ORGANIZATION_UPDATE");
        repository.delete(require(id));
    }

    private Holiday require(UUID id) {
        return repository.findById(id).filter(h -> authorization.requireOrganizationId().equals(h.getOrganizationId())
                && (h.getBranchId() == null || authorization.requireBranchId().equals(h.getBranchId()))).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Holiday not found"));
    }

    private void requireScope(UUID organizationId, UUID branchId) {
        authorization.requireOrganizationMatch(organizationId);
        if (branchId != null && !authorization.requireBranchId().equals(branchId)) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Holiday not found");
        }
    }

    private void requireOrganization(UUID organizationId) {
        if (organizationId == null || !organizationRepository.existsById(organizationId)) {
            throw new ResourceNotFoundException(ORGANIZATION_NOT_FOUND_CODE, "Organization not found");
        }
    }
}
