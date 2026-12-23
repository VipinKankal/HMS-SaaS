package com.hms.modules.caretemplate.validation;

import com.hms.modules.caretemplate.dto.request.CareTemplateRequest;
import com.hms.modules.caretemplate.entity.CareTemplateCategory;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class CareTemplateCategoryValidator
        implements ConstraintValidator<ValidCareTemplateCategory, CareTemplateRequest> {
    @Override
    public boolean isValid(CareTemplateRequest request, ConstraintValidatorContext context) {
        if (request == null || request.category() != CareTemplateCategory.OTHER) {
            return true;
        }
        if (request.customCategoryName() != null && !request.customCategoryName().isBlank()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("customCategoryName")
                .addConstraintViolation();
        return false;
    }
}
