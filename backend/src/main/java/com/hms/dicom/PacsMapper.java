package com.hms.dicom;

import java.util.List;

final class PacsMapper {

    private PacsMapper() { }

    static DicomSeriesResponse toSeriesResponse(DicomSeries entity) {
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

    static DicomInstanceResponse toInstanceResponse(DicomInstance entity) {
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

    static DicomStudyDetailResponse toDetailResponse(DicomStudy study,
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
