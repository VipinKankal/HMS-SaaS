package com.hms.dicom.mapper;

import java.util.List;

import com.hms.dicom.dto.response.DicomInstanceResponse;
import com.hms.dicom.dto.response.DicomSeriesResponse;
import com.hms.dicom.dto.response.DicomStudyDetailResponse;
import com.hms.dicom.entity.DicomInstance;
import com.hms.dicom.entity.DicomSeries;
import com.hms.dicom.entity.DicomStudy;
public final class PacsMapper {

    private PacsMapper() { }

    public static DicomSeriesResponse toSeriesResponse(DicomSeries entity) {
        return new DicomSeriesResponse(
                entity.getId(),
                entity.getSeriesinstanceuid(),
                entity.getSeriesnumber(),
                entity.getModality(),
                entity.getSeriesdescription(),
                entity.getPacsseriesid(),
                entity.getStatus(),
                entity.getCreatedat(),
                entity.getUpdatedat());
    }

    public static DicomInstanceResponse toInstanceResponse(DicomInstance entity) {
        return new DicomInstanceResponse(
                entity.getId(),
                entity.getSopInstanceUid(),
                entity.getInstanceNumber(),
                entity.getPacsInstanceId(),
                entity.getStorageReference(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static DicomStudyDetailResponse toDetailResponse(DicomStudy study,
                                                     List<DicomSeriesResponse> series) {
        return new DicomStudyDetailResponse(
                study.getId(),
                study.getRadiologyStudyId(),
                study.getStudyInstanceUid(),
                study.getAccessionNumber(),
                study.getPatientId(),
                study.getPacsSystem(),
                study.getPacsStudyId(),
                study.getStudyDate(),
                study.getStudyDescription(),
                study.getStatus(),
                series,
                study.getCreatedAt(),
                study.getUpdatedAt());
    }
}
