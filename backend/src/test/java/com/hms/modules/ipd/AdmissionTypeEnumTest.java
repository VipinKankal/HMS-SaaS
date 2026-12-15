package com.hms.modules.ipd;

import com.hms.modules.ipd.enums.AdmissionType;
import com.hms.modules.ipd.enums.LegacyAdmissionTypeCode;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class AdmissionTypeEnumTest {
    @Test
    void containsExactlyTheApprovedCodesAndLabels() {
        assertThat(Arrays.stream(AdmissionType.values()).map(admissionType -> admissionType.name()).toList())
                .containsExactly(
                        "EMERGENCY", "ELECTIVE", "MEDICAL", "SURGICAL",
                        "MATERNITY", "DAY_CARE", "OBSERVATION", "TRANSFER");
        assertThat(Arrays.stream(AdmissionType.values())
            .map(admissionType -> admissionType.getDisplayLabel()).toList())
                .containsExactly(
                        "Emergency", "Elective", "Medical", "Surgical",
                        "Maternity", "Day Care", "Observation", "Inter-hospital Transfer");
    }

    @Test
    void parsesOnlyApprovedCodes() {
        assertThat(AdmissionType.fromCode(" emergency ")).contains(AdmissionType.EMERGENCY);
        assertThat(AdmissionType.fromCode("CUSTOM_OBS")).isEmpty();
        assertThat(AdmissionType.fromCode(null)).isEmpty();
    }

    @Test
    void keepsLegacyCodesReadableButOutsideSelectableEnum() {
        assertThat(Arrays.stream(LegacyAdmissionTypeCode.values())
                .map(legacyAdmissionTypeCode -> legacyAdmissionTypeCode.name()).toList())
                .containsExactly("PLANNED", "DIRECT");
        assertThat(LegacyAdmissionTypeCode.fromCode(" planned "))
                .contains(LegacyAdmissionTypeCode.PLANNED);
        assertThat(AdmissionType.fromCode("PLANNED")).isEmpty();
        assertThat(AdmissionType.fromCode("DIRECT")).isEmpty();
    }
}
