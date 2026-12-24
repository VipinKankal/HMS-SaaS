package com.hms.modules.clinical;

import com.hms.modules.clinical.dto.request.InvestigationItemRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class InvestigationItemRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectsBlankNamesAndMissingInHouseCatalogIds() {
        var blankName = new InvestigationItemRequest("  ", "LAB", "CUSTOM", null, null, false);
        var missingCatalogId = new InvestigationItemRequest(
                "CBC", "LAB", "IN_HOUSE", null, null, false);

        assertThat(validator.validate(blankName))
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("name"));
        assertThat(validator.validate(missingCatalogId))
                .anyMatch(violation -> violation.getPropertyPath().toString()
                        .equals("catalogReferenceValid"));
    }

    @Test
    void rejectsCatalogIdsOnExternalAndCustomItems() {
        UUID catalogId = UUID.randomUUID();

        assertThat(validator.validate(new InvestigationItemRequest(
                "Outside CBC", "LAB", "EXTERNAL", catalogId, null, false))).isNotEmpty();
        assertThat(validator.validate(new InvestigationItemRequest(
                "Custom CBC", "LAB", "CUSTOM", catalogId, null, false))).isNotEmpty();
    }
}
