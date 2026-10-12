package com.hms.dicom;

import java.util.List;

/**
 * Abstraction over the PACS/DICOM store (§33). HMS keeps only metadata/references; the actual
 * image binaries always remain inside the PACS. Implementations must never fabricate a success
 * when the underlying PACS is unreachable.
 */
public interface PacsClient {

    /**
     * Creates (or resolves) a study reference in the PACS for the supplied registration.
     */
    PacsStudyReference createStudyReference(PacsStudyRegistration registration);

    /**
     * Returns study-level metadata for a Study Instance UID.
     */
    PacsStudyMetadata getStudy(String studyInstanceUid);

    /**
     * Returns the series under a Study Instance UID.
     */
    List<PacsSeriesMetadata> getSeries(String studyInstanceUid);

    /**
     * Returns a single instance identified by its Series and SOP Instance UIDs.
     */
    PacsInstanceMetadata getInstance(String seriesInstanceUid, String sopInstanceUid);

    /**
     * Returns a controlled viewer URL for a Study Instance UID.
     */
    String getViewerUrl(String studyInstanceUid);

    /**
     * Probes PACS reachability. Must not throw; returns DOWN on any failure.
     */
    PacsHealth healthCheck();
}
