package com.hms.modules.receptionist.service;

import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.dto.response.BedResponse;
import com.hms.modules.ipd.mapper.AdmissionMapper;
import com.hms.modules.ipd.mapper.BedMapper;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.BedRepository;
import com.hms.security.AuthorizationService;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceptionistIpdReadService {
    private final AdmissionRepository admissions;
    private final BedRepository beds;
    private final AuthorizationService authorization;

    public ReceptionistIpdReadService(AdmissionRepository admissions, BedRepository beds,
                                     AuthorizationService authorization) {
        this.admissions = admissions;
        this.beds = beds;
        this.authorization = authorization;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdmissionResponse> admissions(String status, int page, int size) {
        authorization.requirePermission("RECEP_ADMISSION_VIEW");
        var result = admissions.searchByOrgAndBranch(authorization.requireOrganizationId(),
                authorization.requireBranchId(), status == null || status.isBlank() ? null : status,
                null, null, PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "admittedAt")));
        return PageResponse.from(result, AdmissionMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<BedResponse> beds(String status, int page, int size) {
        authorization.requirePermission("RECEP_BED_VIEW");
        var result = beds.searchByOrgAndBranch(authorization.requireOrganizationId(),
                authorization.requireBranchId(), null, null, status == null || status.isBlank() ? null : status,
                PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "bedNumber")));
        return PageResponse.from(result, BedMapper::toResponse);
    }
}
