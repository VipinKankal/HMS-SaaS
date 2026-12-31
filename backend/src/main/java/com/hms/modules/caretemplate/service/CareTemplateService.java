package com.hms.modules.caretemplate.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.caretemplate.dto.request.CareTemplateRequest;
import com.hms.modules.caretemplate.dto.request.CareTemplateMedicineRequest;
import com.hms.modules.caretemplate.dto.response.CareTemplateMedicineResponse;
import com.hms.modules.caretemplate.dto.response.CareTemplateResponse;
import com.hms.modules.caretemplate.entity.CareTemplate;
import com.hms.modules.caretemplate.entity.CareTemplateCategory;
import com.hms.modules.caretemplate.entity.CareTemplateMedicine;
import com.hms.modules.caretemplate.repository.CareTemplateRepository;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.Comparator;

@Service
public class CareTemplateService {
    private final AuthorizationService authorization;
    private final CareTemplateRepository repository;

    public CareTemplateService(AuthorizationService authorization, CareTemplateRepository repository) {
        this.authorization = authorization;
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<CareTemplateResponse> list() {
        Scope scope = scope();
        return repository.findAllByOrganizationIdAndBranchIdAndOwnerUserIdOrderByUpdatedAtDesc(
                        scope.organizationId(), scope.branchId(), scope.userId())
                .stream().map(CareTemplateService::toResponse).toList();
    }

    @Transactional
    public CareTemplateResponse create(CareTemplateRequest request) {
        Scope scope = scope();
        CareTemplate template = new CareTemplate();
        template.setOrganizationId(scope.organizationId());
        template.setBranchId(scope.branchId());
        template.setOwnerUserId(scope.userId());
        apply(template, request);
        return toResponse(repository.save(template));
    }

    @Transactional
    public CareTemplateResponse update(UUID id, CareTemplateRequest request) {
        Scope scope = scope();
        CareTemplate template = repository.findByIdAndOrganizationIdAndBranchIdAndOwnerUserId(
                        id, scope.organizationId(), scope.branchId(), scope.userId())
                .orElseThrow(() -> new ResourceNotFoundException("CARE_TEMPLATE_NOT_FOUND",
                        "Care template not found"));
        apply(template, request);
        return toResponse(repository.save(template));
    }

    @Transactional
    public CareTemplateResponse setFavorite(UUID id, boolean isFavorite) {
        Scope scope = scope();
        CareTemplate template = repository.findByIdAndOrganizationIdAndBranchIdAndOwnerUserId(
                        id, scope.organizationId(), scope.branchId(), scope.userId())
                .orElseThrow(() -> new ResourceNotFoundException("CARE_TEMPLATE_NOT_FOUND",
                        "Care template not found"));
        template.setFavorite(isFavorite);
        return toResponse(repository.save(template));
    }

    @Transactional
    public void delete(UUID id) {
        Scope scope = scope();
        CareTemplate template = repository.findByIdAndOrganizationIdAndBranchIdAndOwnerUserId(
                        id, scope.organizationId(), scope.branchId(), scope.userId())
                .orElseThrow(() -> new ResourceNotFoundException("CARE_TEMPLATE_NOT_FOUND",
                        "Care template not found"));
        repository.delete(template);
    }

    private Scope scope() {
        authorization.requireRole("DOCTOR");
        return new Scope(authorization.requireOrganizationId(), authorization.requireBranchId(),
                authorization.currentUserId());
    }

    private static void apply(CareTemplate template, CareTemplateRequest request) {
        template.setTemplateName(request.templateName().trim());
        template.setCategory(request.category());
        template.setCustomCategoryLabel(request.category() == CareTemplateCategory.OTHER
                ? request.customCategoryName().trim() : null);
        template.setInstructions(request.instructions().trim());
        template.getMedicines().clear();
        request.medicines().forEach(medicine -> template.getMedicines().add(toEntity(template, medicine)));
    }

    private static CareTemplateMedicine toEntity(CareTemplate template, CareTemplateMedicineRequest request) {
        CareTemplateMedicine medicine = new CareTemplateMedicine();
        medicine.setCareTemplate(template);
        medicine.setMedicineName(request.medicineName().trim());
        medicine.setDose(trimToNull(request.dose()));
        medicine.setFrequency(trimToNull(request.frequency()));
        medicine.setDurationValue(request.durationValue());
        medicine.setDurationUnit(request.durationUnit());
        medicine.setFoodTiming(request.foodTiming());
        medicine.setQuantity(request.quantity());
        medicine.setSortOrder(request.sortOrder());
        return medicine;
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static CareTemplateResponse toResponse(CareTemplate template) {
        return new CareTemplateResponse(template.getId(), template.getTemplateName(), template.getCategory(),
                template.getCustomCategoryLabel(), template.isFavorite(), template.getInstructions(),
                template.getMedicines().stream()
                        .sorted(Comparator.comparing((CareTemplateMedicine medicine) -> medicine.getSortOrder(),
                                Comparator.nullsLast(Comparator.naturalOrder())))
                        .map(medicine -> new CareTemplateMedicineResponse(medicine.getMedicineName(),
                                medicine.getDose(), medicine.getFrequency(), medicine.getDurationValue(),
                                medicine.getDurationUnit(), medicine.getFoodTiming(), medicine.getSortOrder(),
                                medicine.getQuantity()))
                        .toList(),
                template.getCreatedAt(), template.getUpdatedAt());
    }

    private record Scope(UUID organizationId, UUID branchId, UUID userId) { }
}
