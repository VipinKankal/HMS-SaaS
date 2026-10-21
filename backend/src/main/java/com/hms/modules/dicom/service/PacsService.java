package com.hms.modules.dicom.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.dicom.DicomUidFactory;
import com.hms.modules.dicom.dto.request.PacsStudyRegistrationRequest;
import com.hms.modules.dicom.dto.response.DicomInstanceResponse;
import com.hms.modules.dicom.dto.response.DicomSeriesResponse;
import com.hms.modules.dicom.dto.response.DicomStudyDetailResponse;
import com.hms.modules.dicom.dto.response.PacsHealthResponse;
import com.hms.modules.dicom.dto.response.PacsInstanceMetadata;
import com.hms.modules.dicom.dto.response.PacsSeriesMetadata;
import com.hms.modules.dicom.dto.response.PacsStudyReference;
import com.hms.modules.dicom.dto.response.PacsViewerResponse;
import com.hms.modules.dicom.entity.DicomInstance;
import com.hms.modules.dicom.entity.DicomSeries;
import com.hms.modules.dicom.entity.DicomStudy;
import com.hms.modules.dicom.entity.PacsStudyRegistration;
import com.hms.modules.dicom.mapper.PacsMapper;
import com.hms.modules.dicom.PacsClient;
import com.hms.modules.dicom.repository.DicomInstanceRepository;
import com.hms.modules.dicom.repository.DicomSeriesRepository;
import com.hms.modules.dicom.repository.DicomStudyRepository;
import com.hms.modules.radiology.entity.RadiologyOrder;
import com.hms.modules.radiology.entity.RadiologyStudy;
import com.hms.modules.radiology.service.RadiologyOrderService;
import com.hms.modules.radiology.service.RadiologyStudyService;
import com.hms.modules.subscription.service.SubscriptionFeatureService;
/**
 * DICOM/PACS integration service (§33, §34, §59).
 *
 * <p>HMS persists only DICOM metadata/references; image binaries stay in the PACS. Every operation
 * enforces authentication, organization/branch scope, the radiology subscription feature, dedicated
 * PACS permissions and audit. Study, series and SOP identifiers are generated independently.</p>
 */
@Service
public class PacsService {

    static final String PERMISSION_STUDY_CREATE = "PACS_STUDY_CREATE";
    static final String PERMISSION_STUDY_SYNC = "PACS_STUDY_SYNC";
    static final String PERMISSION_VIEW = "PACS_VIEW";
    static final String PERMISSION_HEALTH_VIEW = "PACS_HEALTH_VIEW";

    private static final String FEATURE_RADIOLOGY = "RADIOLOGY_ENABLED";
    private static final String AUDIT_MODULE = "PACS";
    private static final String AUDIT_ENTITY_TYPE = "DicomStudy";
    private static final String STATUS_REGISTERED = "REGISTERED";
    private static final String STATUS_SYNCED = "SYNCED";

    private static final String STUDY_NOT_FOUND_CODE = "PACS_STUDY_NOT_FOUND";
    private static final String SERIES_NOT_FOUND_CODE = "PACS_SERIES_NOT_FOUND";
    private static final String ALREADY_REGISTERED_CODE = "PACS_STUDY_ALREADY_REGISTERED";

    private final DicomStudyRepository studyRepository;
    private final DicomSeriesRepository seriesRepository;
    private final DicomInstanceRepository instanceRepository;
    private final RadiologyStudyService radiologyStudyService;
    private final RadiologyOrderService radiologyOrderService;
    private final PacsClient pacsClient;
    private final DicomUidFactory uidFactory;
    private final SubscriptionFeatureService featureService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public PacsService(DicomStudyRepository studyRepository,
                       DicomSeriesRepository seriesRepository,
                       DicomInstanceRepository instanceRepository,
                       RadiologyStudyService radiologyStudyService,
                       RadiologyOrderService radiologyOrderService,
                       PacsClient pacsClient,
                       DicomUidFactory uidFactory,
                       SubscriptionFeatureService featureService,
                       AuthorizationService authorizationService,
                       AuditService auditService) {
        this.studyRepository = studyRepository;
        this.seriesRepository = seriesRepository;
        this.instanceRepository = instanceRepository;
        this.radiologyStudyService = radiologyStudyService;
        this.radiologyOrderService = radiologyOrderService;
        this.pacsClient = pacsClient;
        this.uidFactory = uidFactory;
        this.featureService = featureService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    /**
     * Registers a PACS study reference for a radiology study and persists the DICOM metadata.
     */
    @Transactional
    public DicomStudyDetailResponse registerStudy(PacsStudyRegistrationRequest request) {
        authorizationService.requirePermission(PERMISSION_STUDY_CREATE);
        requireFeature();
        RadiologyStudy radiologyStudy = radiologyStudyService.requireStudy(request.radiologyStudyId());
        RadiologyOrder order = radiologyOrderService.requireOrder(radiologyStudy.getRadiologyOrderId());
        requireBranchMatch(order.getBranchId());

        if (studyRepository.findByRadiologyStudyId(request.radiologyStudyId()).isPresent()) {
            throw new ConflictException(ALREADY_REGISTERED_CODE,
                    "A PACS study is already registered for this radiology study");
        }

        String proposedStudyUid = uidFactory.newStudyUid();
        PacsStudyReference reference = pacsClient.createStudyReference(new PacsStudyRegistration(
                order.getAccessionNumber(),
                proposedStudyUid,
                order.getPatientId(),
                request.patientName(),
                request.modality(),
                request.studyDescription(),
                request.studyDate()));

        DicomStudy study = new DicomStudy();
        study.setRadiologyStudyId(request.radiologyStudyId());
        study.setStudyInstanceUid(reference.studyInstanceUid());
        study.setAccessionNumber(order.getAccessionNumber());
        study.setPatientId(order.getPatientId());
        study.setPacsSystem(reference.pacsSystem());
        study.setPacsStudyId(reference.pacsStudyId());
        study.setStudyDate(request.studyDate() != null ? request.studyDate() : java.time.LocalDate.now());
        study.setStudyDescription(request.studyDescription());
        study.setStatus(STATUS_REGISTERED);
        Instant now = Instant.now();
        study.setCreatedAt(now);
        study.setUpdatedAt(now);
        DicomStudy saved = studyRepository.save(study);

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PACS_STUDY_REGISTERED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));

        return PacsMapper.toDetailResponse(saved, List.of());
    }

    /**
     * Pulls series metadata from the PACS and upserts it into the local catalogue.
     */
    @Transactional
    public DicomStudyDetailResponse syncStudy(UUID dicomStudyId) {
        authorizationService.requirePermission(PERMISSION_STUDY_SYNC);
        requireFeature();
        DicomStudy study = requireStudy(dicomStudyId);
        requireAccess(study);

        List<PacsSeriesMetadata> remoteSeries = pacsClient.getSeries(study.getStudyInstanceUid());
        Instant now = Instant.now();
        for (PacsSeriesMetadata metadata : remoteSeries) {
            if (metadata.seriesInstanceUid() == null) {
                continue;
            }
            DicomSeries series = seriesRepository
                    .findByDicomStudyIdAndSeriesInstanceUid(study.getId(), metadata.seriesInstanceUid())
                    .orElseGet(DicomSeries::new);
            series.setDicomstudyid(study.getId());
            series.setSeriesinstanceuid(metadata.seriesInstanceUid());
            series.setSeriesnumber(metadata.seriesNumber());
            series.setModality(metadata.modality());
            series.setSeriesdescription(metadata.seriesDescription());
            series.setPacsseriesid(metadata.pacsSeriesId());
            series.setStatus(STATUS_SYNCED);
            if (series.getCreatedat() == null) {
                series.setCreatedat(now);
            }
            series.setUpdatedat(now);
            seriesRepository.save(series);
        }
        study.setStatus(STATUS_SYNCED);
        study.setUpdatedAt(now);
        studyRepository.save(study);

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PACS_STUDY_SYNCED", AUDIT_ENTITY_TYPE, study.getId())
                .withPatient(study.getPatientId())
                .withSnapshot(null, java.util.Map.of("seriesCount", remoteSeries.size())));

        return detail(study);
    }

    /**
     * Fetches and persists a single DICOM instance identified by its Series and SOP Instance UIDs.
     */
    @Transactional
    public DicomInstanceResponse fetchInstance(UUID dicomStudyId, String seriesInstanceUid, String sopInstanceUid) {
        authorizationService.requirePermission(PERMISSION_STUDY_SYNC);
        requireFeature();
        DicomStudy study = requireStudy(dicomStudyId);
        requireAccess(study);
        DicomSeries series = seriesRepository
                .findByDicomStudyIdAndSeriesInstanceUid(dicomStudyId, seriesInstanceUid)
                .orElseThrow(() -> new ResourceNotFoundException(SERIES_NOT_FOUND_CODE,
                        "DICOM series not found for this study"));

        PacsInstanceMetadata metadata = pacsClient.getInstance(seriesInstanceUid, sopInstanceUid);
        if (metadata == null || metadata.sopInstanceUid() == null) {
            throw new ResourceNotFoundException(STUDY_NOT_FOUND_CODE, "DICOM instance not found in PACS");
        }
        DicomInstance instance = instanceRepository
                .findByDicomSeriesIdAndSopInstanceUid(series.getId(), metadata.sopInstanceUid())
                .orElseGet(DicomInstance::new);
        instance.setDicomSeriesId(series.getId());
        instance.setSopInstanceUid(metadata.sopInstanceUid());
        instance.setInstanceNumber(metadata.instanceNumber());
        instance.setPacsInstanceId(metadata.pacsInstanceId());
        instance.setStorageReference(metadata.storageReference());
        instance.setStatus(STATUS_SYNCED);
        Instant now = Instant.now();
        if (instance.getCreatedAt() == null) {
            instance.setCreatedAt(now);
        }
        instance.setUpdatedAt(now);
        DicomInstance saved = instanceRepository.save(instance);

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PACS_INSTANCE_FETCHED", "DicomInstance", saved.getId())
                .withPatient(study.getPatientId()));

        return PacsMapper.toInstanceResponse(saved);
    }

    @Transactional(readOnly = true)
    public DicomStudyDetailResponse getStudy(UUID dicomStudyId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        DicomStudy study = requireStudy(dicomStudyId);
        requireAccess(study);
        return detail(study);
    }

    @Transactional(readOnly = true)
    public List<DicomSeriesResponse> listSeries(UUID dicomStudyId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        DicomStudy study = requireStudy(dicomStudyId);
        requireAccess(study);
        return loadSeries(study.getId());
    }

    @Transactional(readOnly = true)
    public List<DicomInstanceResponse> listInstances(UUID dicomStudyId, String seriesInstanceUid) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        DicomStudy study = requireStudy(dicomStudyId);
        requireAccess(study);
        DicomSeries series = seriesRepository
                .findByDicomStudyIdAndSeriesInstanceUid(dicomStudyId, seriesInstanceUid)
                .orElseThrow(() -> new ResourceNotFoundException(SERIES_NOT_FOUND_CODE,
                        "DICOM series not found for this study"));
        return instanceRepository.findByDicomSeriesIdOrderByInstanceNumberAsc(series.getId()).stream()
                .map(PacsMapper::toInstanceResponse)
                .toList();
    }

    @Transactional
    public PacsViewerResponse getViewerUrl(UUID dicomStudyId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        DicomStudy study = requireStudy(dicomStudyId);
        requireAccess(study);
        String viewerUrl = pacsClient.getViewerUrl(study.getStudyInstanceUid());
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PACS_VIEWER_OPENED", AUDIT_ENTITY_TYPE, study.getId())
                .withPatient(study.getPatientId()));
        return new PacsViewerResponse(study.getId(), study.getStudyInstanceUid(), viewerUrl);
    }

    @Transactional(readOnly = true)
    public List<DicomStudyDetailResponse> listByRadiologyStudy(UUID radiologyStudyId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        radiologyStudyService.requireStudy(radiologyStudyId);
        return studyRepository.findByRadiologyStudyId(radiologyStudyId)
                .map(study -> List.of(detail(study)))
                .orElseGet(List::of);
    }

    @Transactional(readOnly = true)
    public List<DicomStudyDetailResponse> listStudies() {
        authorizationService.requirePermission(PERMISSION_VIEW);
        return studyRepository.findAll().stream()
                .filter(this::canAccess)
                .map(this::detail)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DicomInstanceResponse> listInstancesBySeries(String seriesReference) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        DicomSeries series = resolveSeries(seriesReference);
        DicomStudy study = requireStudy(series.getDicomstudyid());
        requireAccess(study);
        return instanceRepository.findByDicomSeriesIdOrderByInstanceNumberAsc(series.getId()).stream()
                .map(PacsMapper::toInstanceResponse)
                .toList();
    }

    @Transactional
    public void syncStudyByStudyInstanceUid(String studyInstanceUid) {
        authorizationService.requirePermission(PERMISSION_STUDY_SYNC);
        requireFeature();
        DicomStudy study = studyRepository.findByStudyInstanceUid(studyInstanceUid)
                .orElseThrow(() -> new ResourceNotFoundException(STUDY_NOT_FOUND_CODE,
                        "DICOM study not found for StudyInstanceUID: " + studyInstanceUid));
        requireAccess(study);
        syncStudy(study.getId());
    }

    @Transactional
    public void syncSeriesByInstanceUid(String seriesInstanceUid) {
        authorizationService.requirePermission(PERMISSION_STUDY_SYNC);
        requireFeature();
        DicomSeries series = seriesRepository.findFirstBySeriesInstanceUid(seriesInstanceUid)
                .orElseThrow(() -> new ResourceNotFoundException(SERIES_NOT_FOUND_CODE,
                        "DICOM series not found for SeriesInstanceUID: " + seriesInstanceUid));
        DicomStudy study = requireStudy(series.getDicomstudyid());
        requireAccess(study);
        List<PacsSeriesMetadata> remoteSeries = pacsClient.getSeries(study.getStudyInstanceUid());
        Instant now = Instant.now();
        for (PacsSeriesMetadata metadata : remoteSeries) {
            if (metadata.seriesInstanceUid() == null) {
                continue;
            }
            if (!metadata.seriesInstanceUid().equals(seriesInstanceUid)) {
                continue;
            }
            DicomSeries existingSeries = seriesRepository
                    .findByDicomStudyIdAndSeriesInstanceUid(study.getId(), metadata.seriesInstanceUid())
                    .orElseGet(DicomSeries::new);
            existingSeries.setDicomstudyid(study.getId());
            existingSeries.setSeriesinstanceuid(metadata.seriesInstanceUid());
            existingSeries.setSeriesnumber(metadata.seriesNumber());
            existingSeries.setModality(metadata.modality());
            existingSeries.setSeriesdescription(metadata.seriesDescription());
            existingSeries.setPacsseriesid(metadata.pacsSeriesId());
            existingSeries.setStatus(STATUS_SYNCED);
            if (existingSeries.getCreatedat() == null) {
                existingSeries.setCreatedat(now);
            }
            existingSeries.setUpdatedat(now);
            seriesRepository.save(existingSeries);
        }
        study.setStatus(STATUS_SYNCED);
        study.setUpdatedAt(now);
        studyRepository.save(study);

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PACS_WEBHOOK_SYNC", AUDIT_ENTITY_TYPE, study.getId())
                .withPatient(study.getPatientId())
                .withSnapshot(null, java.util.Map.of("seriesInstanceUid", seriesInstanceUid)));
    }

    private DicomSeries resolveSeries(String seriesReference) {
        UUID seriesId = null;
        try {
            seriesId = UUID.fromString(seriesReference);
        } catch (IllegalArgumentException ignored) {
            seriesId = null;
        }
        if (seriesId != null) {
            Optional<DicomSeries> byId = seriesRepository.findById(seriesId);
            if (byId.isPresent()) {
                return byId.get();
            }
        }
        return seriesRepository.findFirstBySeriesInstanceUid(seriesReference)
                .orElseThrow(() -> new ResourceNotFoundException(SERIES_NOT_FOUND_CODE,
                        "DICOM series not found"));
    }

    private boolean canAccess(DicomStudy study) {
        try {
            requireAccess(study);
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    @Transactional(readOnly = true)
    public PacsHealthResponse healthCheck() {
        authorizationService.requirePermission(PERMISSION_HEALTH_VIEW);
        return PacsHealthResponse.from(pacsClient.healthCheck());
    }

    private DicomStudyDetailResponse detail(DicomStudy study) {
        return PacsMapper.toDetailResponse(study, loadSeries(study.getId()));
    }

    private List<DicomSeriesResponse> loadSeries(UUID dicomStudyId) {
        return seriesRepository.findByDicomStudyIdOrderBySeriesNumberAsc(dicomStudyId).stream()
                .map(PacsMapper::toSeriesResponse)
                .toList();
    }

    private DicomStudy requireStudy(UUID dicomStudyId) {
        return studyRepository.findById(dicomStudyId).orElseThrow(() ->
                new ResourceNotFoundException(STUDY_NOT_FOUND_CODE, "DICOM study not found"));
    }

    private void requireAccess(DicomStudy study) {
        RadiologyStudy radiologyStudy = radiologyStudyService.requireStudy(study.getRadiologyStudyId());
        RadiologyOrder order = radiologyOrderService.requireOrder(radiologyStudy.getRadiologyOrderId());
        requireBranchMatch(order.getBranchId());
    }

    private void requireBranchMatch(UUID branchId) {
        UUID currentBranch = authorizationService.currentUser().branch().orElse(null);
        if (currentBranch != null && branchId != null && !currentBranch.equals(branchId)) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Resource belongs to a different branch");
        }
    }

    private void requireFeature() {
        featureService.requireFeature(
                authorizationService.requireOrganizationId(),
                authorizationService.requireBranchId(),
                FEATURE_RADIOLOGY);
    }
}
