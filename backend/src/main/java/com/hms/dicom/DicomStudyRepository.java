package com.hms.dicom;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DicomStudyRepository extends JpaRepository<DicomStudy, UUID> {

    Optional<DicomStudy> findByRadiologyStudyId(UUID radiologyStudyId);

    Optional<DicomStudy> findByStudyInstanceUid(String studyInstanceUid);

    boolean existsByStudyInstanceUid(String studyInstanceUid);
}
