package com.hms.modules.ipd;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

import com.hms.modules.ipd.dto.request.BedRequest;
import com.hms.modules.ipd.dto.request.RoomRequest;
import com.hms.modules.ipd.dto.request.WardRequest;

class CatalogTypeRequestValidationTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void acceptsPromptWardRoomAndBedTypesAndCustomValues() {
        WardRequest ward = new WardRequest(
                "Pediatric Ward", null, "Private Ward", "ACTIVE", "Legacy", 0, "ANY", null, null);
        RoomRequest room = new RoomRequest(
                UUID.randomUUID(), "R-1", "Isolation Room", "ACTIVE", "R-1", "Main", 4,
                "ANY", null, null);
        BedRequest bed = new BedRequest(
                null, UUID.randomUUID(), "B-1", "Cardiac Bed", "AVAILABLE", "ANY", Set.of(),
                null, true, null, true);

        assertThat(validator.validate(ward)).isEmpty();
        assertThat(validator.validate(room)).isEmpty();
        assertThat(validator.validate(bed)).isEmpty();
    }
}
