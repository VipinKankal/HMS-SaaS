package com.hms.modules.dicom;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

import com.hms.modules.dicom.config.PacsProperties;
class DicomUidFactoryTest {

    private DicomUidFactory factory(String root) {
        PacsProperties properties = new PacsProperties();
        properties.setUidRoot(root);
        return new DicomUidFactory(properties);
    }

    @Test
    void generatesValidSyntacticallyCorrectUids() {
        DicomUidFactory factory = factory("2.25");

        String uid = factory.newStudyUid();

        assertThat(uid).matches("[0-9]+(\\.[0-9]+)*");
        assertThat(uid).startsWith("2.25.");
        assertThat(uid.length()).isLessThanOrEqualTo(64);
    }

    @Test
    void generatesDistinctUidsAcrossCallsAndLevels() {
        DicomUidFactory factory = factory("2.25");
        Set<String> uids = new HashSet<>();

        uids.add(factory.newStudyUid());
        uids.add(factory.newSeriesUid());
        uids.add(factory.newSopUid());
        for (int index = 0; index < 50; index++) {
            uids.add(factory.newStudyUid());
        }

        assertThat(uids).hasSize(53);
    }

    @Test
    void honoursConfiguredEnterpriseRoot() {
        DicomUidFactory factory = factory("1.2.826.0.1.3680043.10.99");

        assertThat(factory.newSeriesUid()).startsWith("1.2.826.0.1.3680043.10.99.");
    }

    @Test
    void rejectsInvalidRootAndFallsBackToReservedArc() {
        DicomUidFactory factory = factory("not-a-root");

        assertThat(factory.newStudyUid()).startsWith("2.25.");
    }

    @Test
    void blankRootUsesReservedArc() {
        DicomUidFactory factory = factory("  ");

        assertThat(factory.newSopUid()).startsWith("2.25.");
    }
}
