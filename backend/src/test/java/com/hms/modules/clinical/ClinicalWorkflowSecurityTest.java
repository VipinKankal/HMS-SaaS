package com.hms.modules.clinical;

import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.hms.modules.clinical.dto.request.ConsultationRequest;
import com.hms.modules.clinical.dto.request.ConsultationMedicineRequest;
import com.hms.modules.clinical.dto.request.InvestigationItemRequest;
import com.hms.modules.clinical.dto.request.DiagnosisRequest;
import com.hms.modules.clinical.entity.Consultation;
import com.hms.modules.clinical.entity.DiagnosisMaster;
import com.hms.modules.clinical.entity.Prescription;
import com.hms.modules.clinical.repository.ConsultationRepository;
import com.hms.modules.clinical.repository.DiagnosisMasterRepository;
import com.hms.modules.clinical.repository.DiagnosisRepository;
import com.hms.modules.clinical.repository.PrescriptionItemRepository;
import com.hms.modules.clinical.repository.PrescriptionRepository;
import com.hms.modules.clinical.service.ClinicalAccessService;
import com.hms.modules.clinical.service.ConsultationService;
import com.hms.modules.clinical.service.DiagnosisService;
import com.hms.modules.clinical.service.PrescriptionService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.modules.opd.entity.OpdVisit;
class ClinicalWorkflowSecurityTest {
    final ConsultationRepository consultations = mock(ConsultationRepository.class);
    final ClinicalAccessService access = mock(ClinicalAccessService.class);
    final com.hms.modules.metering.service.VisitMeteringService meteringService = mock(com.hms.modules.metering.service.VisitMeteringService.class);
    final ConsultationService service = new ConsultationService(
            consultations, access, meteringService, mock(org.springframework.jdbc.core.JdbcTemplate.class));
    final UUID visitId = UUID.randomUUID(), id = UUID.randomUUID();

    Consultation completed() {
        Consultation c = new Consultation(); c.setId(id); c.setOpdVisitId(visitId);
        c.setStatus("COMPLETED"); c.setChiefComplaint("Original clinical content"); c.setCompletedAt(Instant.now());
        return c;
    }
    @Test void completedConsultationCannotBeUpdated() {
        Consultation c = completed();
        when(consultations.findForUpdate(id)).thenReturn(Optional.of(c));
        doThrow(new InvalidStateTransitionException("immutable")).when(access).requireDraft("COMPLETED");
        assertThatThrownBy(() -> service.update(id, new ConsultationRequest(UUID.randomUUID(), "Changed", null, null, null, null, "DRAFT", null)))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThat(c.getChiefComplaint()).isEqualTo("Original clinical content");
        verify(consultations, never()).save(any());
    }
    @Test void amendmentCreatesNewDraftAndPreservesOriginalFinalization() {
        Consultation c = completed(); Instant finalized = c.getCompletedAt();
        OpdVisit visit = BeanUtils.instantiateClass(OpdVisit.class); visit.setPatientId(UUID.randomUUID());
        when(consultations.findForUpdate(id)).thenReturn(Optional.of(c));
        when(access.requireVisit(visitId, "CONSULTATION_AMEND")).thenReturn(visit);
        when(consultations.save(any())).thenAnswer(call -> { Consultation value = call.getArgument(0); if (value.getId() == null) value.setId(UUID.randomUUID()); return value; });
        var correction = service.amend(id);
        assertThat(correction.id()).isNotEqualTo(id);
        assertThat(correction.status()).isEqualTo("DRAFT");
        assertThat(correction.completedAt()).isNull();
        assertThat(c.getStatus()).isEqualTo("AMENDED");
        assertThat(c.getCompletedAt()).isEqualTo(finalized);
        assertThat(c.getChiefComplaint()).isEqualTo("Original clinical content");
        verify(access).audit(eq("CONSULTATION_AMENDED"), eq("Consultation"), eq(id), any(), any(), any());
    }
    @Test void foreignOrUnpermittedVisitCannotBeListedOrCreated() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "denied")).when(access).requireVisit(visitId, "OPD_VIEW");
        assertThatThrownBy(() -> service.listByVisit(visitId)).isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(consultations);
    }
    @Test void updateRejectsInvestigationNamesDuplicatedAfterCaseAndWhitespaceNormalization() {
        var repository = mock(ConsultationRepository.class);
        var jdbc = mock(org.springframework.jdbc.core.JdbcTemplate.class);
        var visitAccess = mock(ClinicalAccessService.class);
        var visit = new OpdVisit();
        visit.setId(visitId);
        visit.setOrganizationId(UUID.randomUUID());
        visit.setBranchId(UUID.randomUUID());
        var consultation = new Consultation();
        consultation.setId(id);
        consultation.setOpdVisitId(visitId);
        consultation.setStatus("DRAFT");
        when(repository.findForUpdate(id)).thenReturn(Optional.of(consultation));
        when(visitAccess.requireVisit(visitId, "CONSULTATION_CREATE")).thenReturn(visit);
        var consultationService = new ConsultationService(repository, visitAccess,
                mock(com.hms.modules.metering.service.VisitMeteringService.class), jdbc);
        var request = new ConsultationRequest(UUID.randomUUID(), null, null, null, null, null,
                "DRAFT", List.of(
                        new InvestigationItemRequest("Outside MRI", "RADIOLOGY", "EXTERNAL", null, null, false),
                        new InvestigationItemRequest(" outside   mri ", "RADIOLOGY", "CUSTOM", null, null, false)));

        assertThatThrownBy(() -> consultationService.update(id, request))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessageContaining("Duplicate investigations");
        verify(repository, never()).save(any());
    }
    @Test void completedPrescriptionCannotBeReactivated() {
        var repository = mock(PrescriptionRepository.class);
        var items = mock(PrescriptionItemRepository.class);
        Prescription prescription = new Prescription(); prescription.setId(id); prescription.setOpdVisitId(visitId); prescription.setStatus("COMPLETED");
        when(repository.findForUpdate(id)).thenReturn(Optional.of(prescription));
        doThrow(new InvalidStateTransitionException("immutable")).when(access).requireDraft("COMPLETED");
        var prescriptions = new PrescriptionService(repository, items, access, mock(com.hms.modules.opd.service.NumberingService.class));
        assertThatThrownBy(() -> prescriptions.activate(id)).isInstanceOf(InvalidStateTransitionException.class);
        verify(repository, never()).save(any());
    }
    @Test void consultationMedicineQuantityIsPersistedAndReturned() {
        var prescriptions = mock(PrescriptionRepository.class);
        var items = mock(PrescriptionItemRepository.class);
        var numbering = mock(com.hms.modules.opd.service.NumberingService.class);
        var visit = BeanUtils.instantiateClass(OpdVisit.class);
        visit.setPatientId(UUID.randomUUID());
        visit.setDoctorId(UUID.randomUUID());
        visit.setOrganizationId(UUID.randomUUID());
        visit.setBranchId(UUID.randomUUID());
        when(access.requireVisit(visitId, "CONSULTATION_CREATE")).thenReturn(visit);
        when(prescriptions.findByOpdVisitId(visitId)).thenReturn(List.of());
        when(prescriptions.save(any())).thenAnswer(call -> {
            Prescription saved = call.getArgument(0);
            saved.setId(id);
            return saved;
        });
        when(items.save(any())).thenAnswer(call -> call.getArgument(0));
        var service = new PrescriptionService(prescriptions, items, access, numbering);
        var quantity = new java.math.BigDecimal("10.500");

        var result = service.saveConsultationMedicines(visitId, List.of(new ConsultationMedicineRequest(
                "Medicine", "1 tablet", "1-0-0", 5, "Days", "After food", null, quantity)), false);

        assertThat(result).singleElement().extracting("quantity").isEqualTo(quantity);
        verify(items).save(argThat(item -> quantity.equals(item.getQuantity())));
    }
    @Test void diagnosisSnapshotsComeFromMasterAndPatientFromVisit() {
        var repository = mock(DiagnosisRepository.class); var masters = mock(DiagnosisMasterRepository.class);
        var visit = BeanUtils.instantiateClass(OpdVisit.class); visit.setPatientId(UUID.randomUUID());
        var master = new DiagnosisMaster(); master.setId(UUID.randomUUID()); master.setCode("CODE"); master.setName("Canonical"); master.setStatus("ACTIVE");
        when(access.requireVisit(visitId, "CONSULTATION_CREATE")).thenReturn(visit);
        when(masters.findById(master.getId())).thenReturn(Optional.of(master));
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
        var result = new DiagnosisService(repository, access, masters).create(visitId, new DiagnosisRequest(master.getId(), "Forged", "Forged", "PRIMARY", null));
        assertThat(result.patientId()).isEqualTo(visit.getPatientId());
        assertThat(result.codeSnapshot()).isEqualTo("CODE");
        assertThat(result.nameSnapshot()).isEqualTo("Canonical");
    }
}
