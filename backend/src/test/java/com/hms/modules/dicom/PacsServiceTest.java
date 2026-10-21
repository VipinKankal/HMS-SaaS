package com.hms.modules.dicom;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.modules.dicom.dto.request.PacsStudyRegistrationRequest;
import com.hms.modules.dicom.dto.response.DicomInstanceResponse;
import com.hms.modules.dicom.dto.response.DicomStudyDetailResponse;
import com.hms.modules.dicom.dto.response.PacsHealth;
import com.hms.modules.dicom.dto.response.PacsHealthResponse;
import com.hms.modules.dicom.dto.response.PacsInstanceMetadata;
import com.hms.modules.dicom.dto.response.PacsSeriesMetadata;
import com.hms.modules.dicom.dto.response.PacsStudyReference;
import com.hms.modules.dicom.dto.response.PacsViewerResponse;
import com.hms.modules.dicom.entity.DicomInstance;
import com.hms.modules.dicom.entity.DicomSeries;
import com.hms.modules.dicom.entity.DicomStudy;
import com.hms.modules.dicom.entity.PacsStudyRegistration;
import com.hms.modules.dicom.repository.DicomInstanceRepository;
import com.hms.modules.dicom.repository.DicomSeriesRepository;
import com.hms.modules.dicom.repository.DicomStudyRepository;
import com.hms.modules.dicom.service.PacsService;
import com.hms.modules.radiology.entity.RadiologyOrder;
import com.hms.modules.radiology.entity.RadiologyStudy;
import com.hms.modules.radiology.service.RadiologyOrderService;
import com.hms.modules.radiology.service.RadiologyStudyService;
import com.hms.modules.subscription.service.SubscriptionFeatureService;
@ExtendWith(MockitoExtension.class)
class PacsServiceTest {

    @Mock private DicomStudyRepository studyRepository;
    @Mock private DicomSeriesRepository seriesRepository;
    @Mock private DicomInstanceRepository instanceRepository;
    @Mock private RadiologyStudyService radiologyStudyService;
    @Mock private RadiologyOrderService radiologyOrderService;
    @Mock private PacsClient pacsClient;
    @Mock private DicomUidFactory uidFactory;
    @Mock private SubscriptionFeatureService featureService;
    @Mock private AuthorizationService authorizationService;
    @Mock private AuditService auditService;

    private PacsService service;

    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID radiologyStudyId = UUID.randomUUID();
    private final UUID orderId = UUID.randomUUID();
    private final UUID patientId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new PacsService(studyRepository, seriesRepository, instanceRepository,
                radiologyStudyService, radiologyOrderService, pacsClient, uidFactory,
                featureService, authorizationService, auditService);
    }

    private AuthenticatedUser user() {
        return new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), organizationId, branchId,
                Set.of(), Set.of(), 1L);
    }

    private RadiologyStudy radiologyStudy() {
        RadiologyStudy study = mock(RadiologyStudy.class);
        when(study.getRadiologyOrderId()).thenReturn(orderId);
        return study;
    }

    private RadiologyOrder order() {
        RadiologyOrder order = mock(RadiologyOrder.class);
        lenient().when(order.getBranchId()).thenReturn(branchId);
        lenient().when(order.getPatientId()).thenReturn(patientId);
        lenient().when(order.getAccessionNumber()).thenReturn("RAD-000001");
        return order;
    }

    private void stubAccess() {
        RadiologyStudy study = radiologyStudy();
        RadiologyOrder order = order();
        when(radiologyStudyService.requireStudy(radiologyStudyId)).thenReturn(study);
        when(radiologyOrderService.requireOrder(orderId)).thenReturn(order);
        when(authorizationService.currentUser()).thenReturn(user());
        lenient().when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        lenient().when(authorizationService.requireBranchId()).thenReturn(branchId);
    }

    @Test
    void registerStudyPersistsGeneratedUidAndAudits() {
        stubAccess();
        when(studyRepository.findByRadiologyStudyId(radiologyStudyId)).thenReturn(Optional.empty());
        when(uidFactory.newStudyUid()).thenReturn("1.2.3");
        when(pacsClient.createStudyReference(any(PacsStudyRegistration.class)))
                .thenReturn(new PacsStudyReference("1.2.3", "PACS-1", "orthanc"));
        when(studyRepository.save(any(DicomStudy.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DicomStudyDetailResponse response = service.registerStudy(new PacsStudyRegistrationRequest(
                radiologyStudyId, "John", "CT", "CHEST", null));

        assertThat(response.studyInstanceUid()).isEqualTo("1.2.3");
        assertThat(response.accessionNumber()).isEqualTo("RAD-000001");
        assertThat(response.status()).isEqualTo("REGISTERED");
        assertThat(response.pacsSystem()).isEqualTo("orthanc");
        verify(studyRepository).save(any(DicomStudy.class));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void registerStudyRejectsDuplicateRegistration() {
        stubAccess();
        when(studyRepository.findByRadiologyStudyId(radiologyStudyId)).thenReturn(Optional.of(new DicomStudy()));

        assertThatThrownBy(() -> service.registerStudy(new PacsStudyRegistrationRequest(
                radiologyStudyId, null, null, null, null)))
                .isInstanceOf(ConflictException.class);
        verify(pacsClient, never()).createStudyReference(any());
    }

    @Test
    void registerStudyPropagatesTenantDenialFromRadiologyStudy() {
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        doThrow(new AuthorizationException("ORGANIZATION_ACCESS_DENIED", "cross tenant"))
                .when(radiologyStudyService).requireStudy(radiologyStudyId);

        assertThatThrownBy(() -> service.registerStudy(new PacsStudyRegistrationRequest(
                radiologyStudyId, null, null, null, null)))
                .isInstanceOf(AuthorizationException.class);
        verify(pacsClient, never()).createStudyReference(any());
    }

    @Test
    void syncStudyUpsertsSeriesAndMarksStudySynced() {
        UUID dicomStudyId = UUID.randomUUID();
        DicomStudy study = new DicomStudy();
        study.setId(dicomStudyId);
        study.setRadiologyStudyId(radiologyStudyId);
        study.setStudyInstanceUid("1.2.3");
        study.setPatientId(patientId);
        when(studyRepository.findById(dicomStudyId)).thenReturn(Optional.of(study));
        stubAccess();
        when(pacsClient.getSeries("1.2.3")).thenReturn(List.of(
                new PacsSeriesMetadata("1.1", "1", "CT", "axial", "PACS-S1", 3)));
        when(seriesRepository.findByDicomStudyIdAndSeriesInstanceUid(dicomStudyId, "1.1"))
                .thenReturn(Optional.empty());
        when(seriesRepository.findByDicomStudyIdOrderBySeriesNumberAsc(dicomStudyId)).thenReturn(List.of());

        service.syncStudy(dicomStudyId);

        assertThat(study.getStatus()).isEqualTo("SYNCED");
        verify(seriesRepository).save(any(DicomSeries.class));
        verify(studyRepository).save(study);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void fetchInstancePersistsSopReference() {
        UUID dicomStudyId = UUID.randomUUID();
        UUID seriesId = UUID.randomUUID();
        DicomStudy study = new DicomStudy();
        study.setId(dicomStudyId);
        study.setRadiologyStudyId(radiologyStudyId);
        study.setStudyInstanceUid("1.2.3");
        DicomSeries series = new DicomSeries();
        series.setId(seriesId);
        series.setDicomstudyid(dicomStudyId);
        series.setSeriesinstanceuid("1.1");
        when(studyRepository.findById(dicomStudyId)).thenReturn(Optional.of(study));
        stubAccess();
        when(seriesRepository.findByDicomStudyIdAndSeriesInstanceUid(dicomStudyId, "1.1"))
                .thenReturn(Optional.of(series));
        when(pacsClient.getInstance("1.1", "1.1.1")).thenReturn(new PacsInstanceMetadata(
                "1.1.1", "1", "INST-1", "1.1", "pacs://store/1.1.1"));
        when(instanceRepository.findByDicomSeriesIdAndSopInstanceUid(seriesId, "1.1.1"))
                .thenReturn(Optional.empty());
        when(instanceRepository.save(any(DicomInstance.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DicomInstanceResponse response = service.fetchInstance(dicomStudyId, "1.1", "1.1.1");

        assertThat(response.sopInstanceUid()).isEqualTo("1.1.1");
        assertThat(response.pacsInstanceId()).isEqualTo("INST-1");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void getViewerUrlReturnsControlledAccessAndAuditsRead() {
        UUID dicomStudyId = UUID.randomUUID();
        DicomStudy study = new DicomStudy();
        study.setId(dicomStudyId);
        study.setRadiologyStudyId(radiologyStudyId);
        study.setStudyInstanceUid("1.2.3");
        when(studyRepository.findById(dicomStudyId)).thenReturn(Optional.of(study));
        stubAccess();
        when(pacsClient.getViewerUrl("1.2.3")).thenReturn("https://viewer.test/1.2.3");

        PacsViewerResponse response = service.getViewerUrl(dicomStudyId);

        assertThat(response.viewerUrl()).isEqualTo("https://viewer.test/1.2.3");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void getStudyRejectsMissingStudy() {
        UUID dicomStudyId = UUID.randomUUID();
        when(studyRepository.findById(dicomStudyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getStudy(dicomStudyId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void healthCheckDelegatesToClient() {
        when(pacsClient.healthCheck()).thenReturn(PacsHealth.up("ok"));

        PacsHealthResponse response = service.healthCheck();

        assertThat(response.status()).isEqualTo("UP");
    }

    @Test
    void missingPermissionIsDenied() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "denied"))
                .when(authorizationService).requirePermission(eq("PACS_VIEW"));

        assertThatThrownBy(() -> service.getStudy(UUID.randomUUID()))
                .isInstanceOf(AuthorizationException.class);
    }
}
