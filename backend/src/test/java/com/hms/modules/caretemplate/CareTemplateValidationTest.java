package com.hms.modules.caretemplate;

import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.modules.caretemplate.controller.CareTemplateController;
import com.hms.modules.caretemplate.dto.request.CareTemplateMedicineRequest;
import com.hms.modules.caretemplate.dto.request.CareTemplateRequest;
import com.hms.modules.caretemplate.entity.CareTemplateCategory;
import com.hms.modules.caretemplate.service.CareTemplateService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CareTemplateValidationTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private CareTemplateService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(CareTemplateService.class);
        mvc = MockMvcBuilders.standaloneSetup(new CareTemplateController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void rejectsBlankOtherCategoryAsFieldValidationErrorAndHttp400() throws Exception {
        var violations = validator.validate(new CareTemplateRequest(
                "Seasonal care", CareTemplateCategory.OTHER, "  ", "Review next week", null));

        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getPropertyPath().toString()).isEqualTo("customCategoryName");

        mvc.perform(post("/api/v1/doctor/care-templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"templateName":"Seasonal care","category":"OTHER",
                                 "customCategoryName":"  ","instructions":"Review next week"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("error.details[0]").value(
                        "customCategoryName: Custom category name is required"));
        verifyNoInteractions(service);
    }

    @Test
    void acceptsOtherCategoryNameAt60CharactersAndRejectsLongerValues() {
        String maxLength = "a".repeat(60);
        var valid = validator.validate(new CareTemplateRequest(
                "Seasonal care", CareTemplateCategory.OTHER, maxLength, "Review next week", null));
        var invalid = validator.validate(new CareTemplateRequest(
                "Seasonal care", CareTemplateCategory.OTHER, maxLength + "a", "Review next week", null));

        assertThat(valid).isEmpty();
        assertThat(invalid).anyMatch(violation ->
                violation.getPropertyPath().toString().equals("customCategoryName"));
    }

    @Test
    void validatesMedicineNameLengthAndPositiveDuration() {
        var invalid = validator.validate(new CareTemplateRequest(
                "Seasonal care",
                CareTemplateCategory.GENERAL_MEDICINE,
                null,
                "Review next week",
                java.util.List.of(new CareTemplateMedicineRequest(
                        "m".repeat(161), null, null, 0, "DAYS", null, 0, null))));

        assertThat(invalid).anyMatch(violation ->
                violation.getPropertyPath().toString().equals("medicines[0].medicineName"));
        assertThat(invalid).anyMatch(violation ->
                violation.getPropertyPath().toString().equals("medicines[0].durationValue"));
    }

    @Test
    void acceptsIndependentFoodTiming() {
        var violations = validator.validate(new CareTemplateRequest(
                "Nasal care",
                CareTemplateCategory.GENERAL_OPD,
                null,
                "Use as directed",
                java.util.List.of(new CareTemplateMedicineRequest(
                        "Saline nasal spray", "2 sprays", "1-1-1", 7,
                        "DAYS", "INDEPENDENT", 0, null))));

        assertThat(violations).isEmpty();
    }

    @Test
    void rejectsNonPositiveMedicineQuantity() {
        var violations = validator.validate(new CareTemplateRequest(
                "Seasonal care",
                CareTemplateCategory.GENERAL_MEDICINE,
                null,
                "Review next week",
                java.util.List.of(new CareTemplateMedicineRequest(
                        "Cetirizine", "1 tablet", "1-0-0", 3, "DAYS", "AFTER_FOOD", 0,
                        java.math.BigDecimal.ZERO))));

        assertThat(violations).anyMatch(violation ->
                violation.getPropertyPath().toString().equals("medicines[0].quantity"));
    }
}
