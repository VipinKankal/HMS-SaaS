package com.hms.modules.dicom.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.dicom.entity.DicomSeries;
public interface DicomSeriesRepository extends JpaRepository<DicomSeries, UUID> {

    List<DicomSeries> findByDicomStudyIdOrderBySeriesNumberAsc(UUID dicomStudyId);

    Optional<DicomSeries> findByDicomStudyIdAndSeriesInstanceUid(UUID dicomStudyId, String seriesInstanceUid);

    Optional<DicomSeries> findFirstBySeriesInstanceUid(String seriesInstanceUid);
}
