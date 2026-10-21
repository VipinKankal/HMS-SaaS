package com.hms.organization.service;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.organization.dto.request.HospitalSettingRequest;
import com.hms.organization.dto.response.HospitalSettingResponse;
import com.hms.organization.entity.HospitalSetting;
import com.hms.organization.mapper.HospitalSettingMapper;
import com.hms.organization.repository.HospitalSettingRepository;
import com.hms.organization.repository.OrganizationRepository;
@Service
public class HospitalSettingService {

    private static final String NOT_FOUND_CODE = "HOSPITAL_SETTING_NOT_FOUND";
    private static final String ORGANIZATION_NOT_FOUND_CODE = "ORGANIZATION_NOT_FOUND";

    private final HospitalSettingRepository repository;
    private final OrganizationRepository organizationRepository;
    private final com.hms.common.security.TenantAdministrationAccessService access;

    public HospitalSettingService(HospitalSettingRepository repository,
                                  OrganizationRepository organizationRepository, com.hms.common.security.TenantAdministrationAccessService access) {
        this.repository = repository;
        this.organizationRepository = organizationRepository;
        this.access=access;
    }

    @Transactional(readOnly = true)
    public HospitalSettingResponse get(UUID organizationId) {
        access.permission("ORGANIZATION_VIEW"); access.requireOrganization(organizationId);
        requireOrganization(organizationId);
        return HospitalSettingMapper.toResponse(requireSetting(organizationId));
    }

    @Transactional
    public HospitalSettingResponse update(UUID organizationId, HospitalSettingRequest request) {
        access.permission("ORGANIZATION_UPDATE"); access.requireOrganization(organizationId);
        requireOrganization(organizationId);
        HospitalSetting entity = repository.findByOrganizationId(organizationId).orElseGet(() -> {
            HospitalSetting created = new HospitalSetting();
            created.setOrganizationId(organizationId);
            created.setCreatedAt(Instant.now());
            return created;
        });
        HospitalSettingMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return HospitalSettingMapper.toResponse(repository.save(entity));
    }

    private HospitalSetting requireSetting(UUID organizationId) {
        return repository.findByOrganizationId(organizationId).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Hospital setting not found"));
    }

    private void requireOrganization(UUID organizationId) {
        if (organizationId == null || !organizationRepository.existsById(organizationId)) {
            throw new ResourceNotFoundException(ORGANIZATION_NOT_FOUND_CODE, "Organization not found");
        }
    }
}
