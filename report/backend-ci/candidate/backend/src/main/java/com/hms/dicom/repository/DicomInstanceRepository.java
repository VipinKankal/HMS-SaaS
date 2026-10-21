package com.hms.modules.dicom.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.dicom.entity.DicomInstance;
public interface DicomInstanceRepository extends JpaRepository<DicomInstance, UUID> {

    List<DicomInstance> findByDicomSeriesIdOrderByInstanceNumberAsc(UUID dicomSeriesId);

    Optional<DicomInstance> findByDicomSeriesIdAndSopInstanceUid(UUID dicomSeriesId, String sopInstanceUid);
}
