package com.hms.modules.receptionist.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.receptionist.dto.response.DoctorAdviceResponse;
import com.hms.modules.receptionist.entity.DoctorAdmissionAdvice;
import com.hms.modules.receptionist.repository.DoctorAdmissionAdviceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class DoctorAdviceService {

    private final DoctorAdmissionAdviceRepository adviceRepository;
    private final AuthorizationService authorizationService;

    public DoctorAdviceService(DoctorAdmissionAdviceRepository adviceRepository,
                               AuthorizationService authorizationService) {
        this.adviceRepository = adviceRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public List<DoctorAdviceResponse> listActiveAdviceForPatient(UUID patientId) {
        authorizationService.requirePermission("RECEP_ADMISSION_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();

        List<DoctorAdmissionAdvice> adviceList = adviceRepository
                .findByOrganizationIdAndBranchIdAndPatientIdAndStatus(
                        orgId, branchId, patientId, "ACTIVE");

        return adviceList.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public DoctorAdviceResponse get(UUID id) {
        authorizationService.requirePermission("RECEP_ADMISSION_VIEW");
        UUID orgId = authorizationService.requireOrganizationId();
        DoctorAdmissionAdvice advice = adviceRepository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("ADVICE_NOT_FOUND", "Admission advice not found"));
        return toResponse(advice);
    }

    private DoctorAdviceResponse toResponse(DoctorAdmissionAdvice entity) {
        DoctorAdviceResponse r = new DoctorAdviceResponse();
        r.setId(entity.getId());
        r.setOrganizationId(entity.getOrganizationId());
        r.setBranchId(entity.getBranchId());
        r.setPatientId(entity.getPatientId());
        r.setDoctorId(entity.getDoctorId());
        r.setAdviceType(entity.getAdviceType());
        r.setClinicalNotes(entity.getClinicalNotes());
        r.setRecommendedWardId(entity.getRecommendedWardId());
        r.setRecommendedAdmissionType(entity.getRecommendedAdmissionType());
        r.setPriority(entity.getPriority());
        r.setStatus(entity.getStatus());
        r.setCreatedAt(entity.getCreatedAt());
        r.setExpiresAt(entity.getExpiresAt());
        return r;
    }
}
