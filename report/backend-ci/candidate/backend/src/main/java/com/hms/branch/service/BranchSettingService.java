package com.hms.modules.branch.service;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.branch.dto.request.BranchSettingRequest;
import com.hms.modules.branch.dto.response.BranchSettingResponse;
import com.hms.modules.branch.entity.BranchSetting;
import com.hms.modules.branch.mapper.BranchSettingMapper;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.branch.repository.BranchSettingRepository;
import com.hms.common.exception.ResourceNotFoundException;
@Service
public class BranchSettingService {

    private static final String NOT_FOUND_CODE = "BRANCH_SETTING_NOT_FOUND";
    private static final String BRANCH_NOT_FOUND_CODE = "BRANCH_NOT_FOUND";

    private final BranchSettingRepository repository;
    private final BranchRepository branchRepository;
    private final com.hms.security.TenantAdministrationAccessService access;

    public BranchSettingService(BranchSettingRepository repository, BranchRepository branchRepository,
                                com.hms.security.TenantAdministrationAccessService access) {
        this.repository = repository;
        this.branchRepository = branchRepository;
        this.access=access;
    }

    @Transactional(readOnly = true)
    public BranchSettingResponse get(UUID branchId) {
        access.permission("BRANCH_VIEW"); access.requireBranch(branchId);
        requireBranch(branchId);
        return BranchSettingMapper.toResponse(requireSetting(branchId));
    }

    @Transactional
    public BranchSettingResponse update(UUID branchId, BranchSettingRequest request) {
        access.permission("BRANCH_UPDATE"); access.requireBranch(branchId);
        requireBranch(branchId);
        BranchSetting entity = repository.findByBranchId(branchId).orElseGet(() -> {
            BranchSetting created = new BranchSetting();
            created.setBranchId(branchId);
            created.setCreatedAt(Instant.now());
            return created;
        });
        BranchSettingMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return BranchSettingMapper.toResponse(repository.save(entity));
    }

    private BranchSetting requireSetting(UUID branchId) {
        return repository.findByBranchId(branchId).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Branch setting not found"));
    }

    private void requireBranch(UUID branchId) {
        if (branchId == null || !branchRepository.existsById(branchId)) {
            throw new ResourceNotFoundException(BRANCH_NOT_FOUND_CODE, "Branch not found");
        }
    }
}
