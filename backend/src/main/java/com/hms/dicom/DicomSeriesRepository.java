package com.hms.dicom;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DicomSeriesRepository extends JpaRepository<DicomSeries, UUID> {

    List<DicomSeries> findByDicomStudyIdOrderBySeriesNumberAsc(UUID dicomStudyId);

    Optional<DicomSeries> findByDicomStudyIdAndSeriesInstanceUid(UUID dicomStudyId, String seriesInstanceUid);
}
