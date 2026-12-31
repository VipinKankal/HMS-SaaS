package com.hms.modules.caretemplate;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.caretemplate.dto.request.CareTemplateRequest;
import com.hms.modules.caretemplate.dto.request.CareTemplateMedicineRequest;
import com.hms.modules.caretemplate.entity.CareTemplate;
import com.hms.modules.caretemplate.entity.CareTemplateCategory;
import com.hms.modules.caretemplate.entity.CareTemplateMedicine;
import com.hms.modules.caretemplate.repository.CareTemplateRepository;
import com.hms.modules.caretemplate.service.CareTemplateService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CareTemplateServiceTest {
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final CareTemplateRepository repository = mock(CareTemplateRepository.class);
    private final CareTemplateService service = new CareTemplateService(authorization, repository);
    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID ownerId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
        when(authorization.currentUserId()).thenReturn(ownerId);
        when(repository.save(any(CareTemplate.class))).thenAnswer(invocation -> {
            CareTemplate template = invocation.getArgument(0);
            template.setId(UUID.randomUUID());
            template.setCreatedAt(Instant.now());
            template.setUpdatedAt(template.getCreatedAt());
            return template;
        });
    }

    @Test
    void trimsAndPersistsOtherCategoryLabel() {
        var response = service.create(new CareTemplateRequest(
                " Seasonal care ", CareTemplateCategory.OTHER, "  Seasonal  ",
                " Review next week ", null));

        assertThat(response.templateName()).isEqualTo("Seasonal care");
        assertThat(response.customCategoryName()).isEqualTo("Seasonal");
        assertThat(response.isFavorite()).isFalse();
        assertThat(response.instructions()).isEqualTo("Review next week");
        verify(authorization).requireRole("DOCTOR");
        verify(repository).save(argThat(template ->
                template.getOrganizationId().equals(organizationId)
                        && template.getBranchId().equals(branchId)
                        && template.getOwnerUserId().equals(ownerId)
                        && template.getCustomCategoryLabel().equals("Seasonal")));
    }

    @Test
    void normalizesCustomLabelToNullForStandardCategories() {
        var response = service.create(new CareTemplateRequest(
                "General medicine", CareTemplateCategory.GENERAL_MEDICINE,
                "Not retained", "Continue current plan", null));

        assertThat(response.customCategoryName()).isNull();
        verify(repository).save(argThat(template -> template.getCustomCategoryLabel() == null));
    }

    @Test
    void createsMultipleMedicinesAndReturnsThemInSortOrder() {
        var response = service.create(new CareTemplateRequest(
                "Seasonal care", CareTemplateCategory.GENERAL_MEDICINE, null, "Review next week",
                List.of(medicine("Paracetamol", "1 tablet", 1),
                        medicine("Cetirizine", "1 tablet", 0))));

        assertThat(response.medicines()).extracting("medicineName")
                .containsExactly("Cetirizine", "Paracetamol");
        assertThat(response.medicines()).extracting("sortOrder").containsExactly(0, 1);
        assertThat(response.medicines()).extracting("quantity")
                .containsExactly(new java.math.BigDecimal("10"), new java.math.BigDecimal("10"));
    }

    @Test
    void updateReplacesMedicinesAndPersistsReorderedList() {
        UUID templateId = UUID.randomUUID();
        CareTemplate existing = new CareTemplate();
        existing.setId(templateId);
        existing.setOrganizationId(organizationId);
        existing.setBranchId(branchId);
        existing.setOwnerUserId(ownerId);
        existing.setFavorite(true);
        existing.getMedicines().add(existingMedicine(existing, "Old medicine", 0));
        when(repository.findByIdAndOrganizationIdAndBranchIdAndOwnerUserId(
                templateId, organizationId, branchId, ownerId)).thenReturn(Optional.of(existing));

        var response = service.update(templateId, new CareTemplateRequest(
                "Seasonal care", CareTemplateCategory.GENERAL_MEDICINE, null, "Review next week",
                List.of(medicine("Second medicine", "1 tablet", 0),
                        medicine("First medicine", "2 tablets", 1))));

        assertThat(response.medicines()).extracting("medicineName")
                .containsExactly("Second medicine", "First medicine");
        assertThat(response.isFavorite()).isTrue();
        assertThat(existing.getMedicines()).hasSize(2);
        assertThat(existing.getMedicines()).extracting("medicineName")
                .containsExactly("Second medicine", "First medicine");
    }

    @Test
    void setsFavoriteOnlyWithinCurrentDoctorScope() {
        UUID templateId = UUID.randomUUID();
        CareTemplate existing = new CareTemplate();
        existing.setId(templateId);
        when(repository.findByIdAndOrganizationIdAndBranchIdAndOwnerUserId(
                templateId, organizationId, branchId, ownerId)).thenReturn(Optional.of(existing));

        var response = service.setFavorite(templateId, true);

        assertThat(response.isFavorite()).isTrue();
        verify(authorization).requireRole("DOCTOR");
        verify(repository).save(argThat(template -> template.isFavorite()));
    }

    @Test
    void cannotSetFavoriteOutsideCurrentDoctorScope() {
        UUID templateId = UUID.randomUUID();
        when(repository.findByIdAndOrganizationIdAndBranchIdAndOwnerUserId(
                templateId, organizationId, branchId, ownerId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setFavorite(templateId, true))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(repository, never()).save(any(CareTemplate.class));
    }

    @Test
    void deletesTemplateOnlyWithinCurrentDoctorScope() {
        UUID templateId = UUID.randomUUID();
        CareTemplate existing = new CareTemplate();
        when(repository.findByIdAndOrganizationIdAndBranchIdAndOwnerUserId(
                templateId, organizationId, branchId, ownerId)).thenReturn(Optional.of(existing));

        service.delete(templateId);

        verify(authorization).requireRole("DOCTOR");
        verify(repository).delete(existing);
    }

    @Test
    void doesNotDeleteTemplateOutsideCurrentDoctorScope() {
        UUID templateId = UUID.randomUUID();
        when(repository.findByIdAndOrganizationIdAndBranchIdAndOwnerUserId(
                templateId, organizationId, branchId, ownerId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(templateId))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(repository, never()).delete(any(CareTemplate.class));
    }

    @Test
    void supportsAdviceOnlyTemplatesWithNoMedicines() {
        var response = service.create(new CareTemplateRequest(
                "Advice only", CareTemplateCategory.GENERAL_OPD, null, "Rest and hydrate", null));

        assertThat(response.medicines()).isEmpty();
    }

    private static CareTemplateMedicineRequest medicine(String name, String dose, int order) {
        return new CareTemplateMedicineRequest(
                name, dose, "1-0-0", 3, "DAYS", "AFTER_FOOD", order,
                new java.math.BigDecimal("10"));
    }

    private static CareTemplateMedicine existingMedicine(CareTemplate template, String name, int order) {
        CareTemplateMedicine medicine = new CareTemplateMedicine();
        medicine.setCareTemplate(template);
        medicine.setMedicineName(name);
        medicine.setDose("1 tablet");
        medicine.setSortOrder(order);
        return medicine;
    }
}
