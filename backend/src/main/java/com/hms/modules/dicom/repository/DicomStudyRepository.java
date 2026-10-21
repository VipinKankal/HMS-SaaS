package com.hms.modules.dicom.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.dicom.entity.DicomStudy;
public interface DicomStudyRepository extends JpaRepository<DicomStudy, UUID> {

    Optional<DicomStudy> findByRadiologyStudyId(UUID radiologyStudyId);

    Optional<DicomStudy> findByStudyInstanceUid(String studyInstanceUid);

    boolean existsByStudyInstanceUid(String studyInstanceUid);
}
