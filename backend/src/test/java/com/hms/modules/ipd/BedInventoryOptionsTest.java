package com.hms.modules.ipd;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.hms.modules.ipd.service.BedInventoryOptions;

class BedInventoryOptionsTest {
    @Test
    void includesPromptBedTypesAndValidatesCustomNamesSeparately() {
        BedInventoryOptions options = new BedInventoryOptions(
                List.of("STANDARD", "ICU", "HDU", "PEDIATRIC", "ISOLATION", "ELECTRIC"),
                List.of("OXYGEN"),
                List.of("ANY"));

        assertThat(options.validType("SEMI_PRIVATE")).isTrue();
        assertThat(options.validType("UNKNOWN")).isFalse();
        assertThat(options.validType("Cardiac Bed")).isFalse();
        assertThat(options.validType("Cardiac Bed", true)).isTrue();
        assertThat(options.validType("<Cardiac Bed>", true)).isFalse();
        assertThat(options.validType("")).isFalse();
        assertThat(options.response().bedTypes()).extracting(BedInventoryOptions.Option::code)
                .contains("SEMI_PRIVATE", "PRIVATE");
    }
}
