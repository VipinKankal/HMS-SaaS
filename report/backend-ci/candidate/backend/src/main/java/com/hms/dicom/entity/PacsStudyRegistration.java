package com.hms.modules.dicom.entity;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Outbound payload used to create a PACS study reference. Accession number originates from the
 * radiology order; the Study Instance UID is generated server-side so the DICOM UID chain
 * (order -&gt; accession -&gt; study -&gt; series -&gt; SOP) is never mixed (§34).
 */
public record PacsStudyRegistration(
        String accessionNumber,
        String studyInstanceUid,
        UUID patientId,
        String patientName,
        String modality,
        String studyDescription,
        LocalDate studyDate) {
}
