package com.hms.dicom;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface DicomStudyRepository extends JpaRepository<DicomStudy, UUID> {
}