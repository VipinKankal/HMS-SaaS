package com.hms.modules.patientbilling;

import com.hms.modules.patientbilling.policy.PatientBillStatusTransitionPolicy;

import com.hms.modules.patientbilling.repository.PatientChargeRepository;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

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
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.master.entity.ServiceMaster;
import com.hms.modules.master.repository.ServiceMasterRepository;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest;
import com.hms.modules.patientbilling.dto.response.PatientBillResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientBillItem;
import com.hms.modules.patientbilling.entity.PatientCharge;
import com.hms.modules.patientbilling.entity.PatientDiscount;
import com.hms.modules.patientbilling.entity.PatientTaxRecord;
import com.hms.modules.patientbilling.repository.PatientBillItemRepository;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientDiscountRepository;
import com.hms.modules.patientbilling.repository.PatientTaxRecordRepository;
import com.hms.modules.patientbilling.service.PatientBillService;
import com.hms.modules.patient.entity.Patient;
import org.springframework.jdbc.core.JdbcTemplate;
@ExtendWith(MockitoExtension.class)
class PatientBillServiceTest {

    @Mock
    private PatientBillRepository repository;
    @Mock
    private PatientBillItemRepository itemRepository;
    @Mock
    private PatientDiscountRepository discountRepository;
    @Mock
    private PatientTaxRecordRepository taxRecordRepository;
    @Mock
    private PatientChargeRepository chargeRepository;
    @Mock
    private com.hms.modules.patient.repository.PatientRepository patientRepository;
    @Mock
    private ServiceMasterRepository serviceMasterRepository;
    @Mock
    private PatientBillStatusTransitionPolicy transitionPolicy;
    @Mock
    private NumberingService numberingService;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private AuditService auditService;
    @Mock
    private JdbcTemplate radiologyJdbc;
    @Mock
    private com.hms.modules.ipd.service.IpdBillPolicy ipdPolicy;

    @InjectMocks
    private PatientBillService service;

    private AtomicReference<PatientBill> savedBill(UUID uuid) {
        AtomicReference<PatientBill> ref = new AtomicReference<>();
        when(repository.save(any(PatientBill.class))).thenAnswer(invocation -> {
            PatientBill bill = invocation.getArgument(0);
            bill.setId(uuid);
            ref.set(bill);
            return bill;
        });
        return ref;
    }

    private void stubContext(UUID organizationId, UUID branchId, String billNumber) {
        lenient().when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        lenient().when(authorizationService.requireBranchId()).thenReturn(branchId);
        lenient().when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(true);
        lenient().when(numberingService.next("PATIENT_BILL", organizationId, branchId, "BL-"))
                .thenReturn(billNumber);
    }

    @Test
    void clinicalOrderAssociationRequiresActivePatientInCurrentOrganizationAndBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        Patient patient = new Patient();
        patient.setId(patientId);
        patient.setStatus("ACTIVE");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId))
                .thenReturn(Optional.of(patient));

        service.validateClinicalOrderAssociation(patientId, null, null);

        verify(patientRepository).findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId);
    }

    @Test
    void clinicalOrderAssociationRejectsInactiveAndCrossBranchPatients() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.validateClinicalOrderAssociation(patientId, null, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Patient");
    }

    @Test
    void clinicalOrderAssociationRejectsOpdVisitsFromAnotherPatientOrBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID visitId = UUID.randomUUID();
        Patient patient = new Patient();
        patient.setId(patientId);
        patient.setStatus("ACTIVE");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId))
                .thenReturn(Optional.of(patient));
        when(radiologyJdbc.queryForObject(
                org.mockito.ArgumentMatchers.contains("from opd_visits"),
                eq(Boolean.class),
                any(Object[].class)))
                .thenReturn(false);

        assertThatThrownBy(() -> service.validateClinicalOrderAssociation(patientId, visitId, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("OPD visit");
    }

    private PatientCharge charge(
            UUID id, ServiceMaster master, UUID patientId, UUID branchId, BigDecimal quantity) {
        PatientCharge charge = new PatientCharge();
        charge.setId(id);
        charge.setOrganizationId(master.getOrganizationId());
        charge.setBranchId(branchId);
        charge.setPatientId(patientId);
        charge.setServiceId(master.getId());
        charge.setQuantity(quantity);
        charge.setUnitPrice(master.getDefaultPrice());
        charge.setGrossAmount(master.getDefaultPrice().multiply(quantity));
        charge.setStatus("ACTIVE");
        return charge;
    }

    private static ServiceMaster serviceMaster(UUID id, UUID organizationId, String name,
                                               BigDecimal price, String taxCode) {
        ServiceMaster master = mock(ServiceMaster.class);
        lenient().when(master.getId()).thenReturn(id);
        lenient().when(master.getOrganizationId()).thenReturn(organizationId);
        lenient().when(master.getName()).thenReturn(name);
        lenient().when(master.getDefaultPrice()).thenReturn(price);
        lenient().when(master.getTaxApplicable()).thenReturn(taxCode != null);
        lenient().when(master.getTaxCode()).thenReturn(taxCode);
        return master;
    }

    @Test
    void createComputesBillTotalsWithoutDiscountOrTax() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID chargeId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();

        ServiceMaster master = serviceMaster(serviceId, organizationId, "Consultation",
                new BigDecimal("1000.0000"), "GST");

        PatientCharge charge = charge(chargeId, master, patientId, branchId, new BigDecimal("1"));
        PatientBillCreateRequest request = new PatientBillCreateRequest(
                patientId, List.of(chargeId), null, null, null, null, null, null, null);

        stubContext(organizationId, branchId, "BL-000001");
        when(chargeRepository.findByIdIn(List.of(chargeId))).thenReturn(List.of(charge));
        when(serviceMasterRepository.findById(serviceId)).thenReturn(Optional.of(master));
        AtomicReference<PatientBill> saved = savedBill(billId);

        PatientBillResponse response = service.create(request);
        PatientBill bill = saved.get();

        assertThat(bill.getBillNumber()).isEqualTo("BL-000001");
        assertThat(bill.getStatus()).isEqualTo("DRAFT");
        assertThat(bill.getGrossAmount()).isEqualTo(new BigDecimal("1000.0000"));
        assertThat(bill.getDiscountAmount()).isEqualByComparingTo("0");
        assertThat(bill.getTaxableAmount()).isEqualTo(new BigDecimal("1000.0000"));
        assertThat(bill.getTaxAmount()).isEqualByComparingTo("0");
        assertThat(bill.getGrandTotal()).isEqualTo(new BigDecimal("1000.0000"));
        assertThat(bill.getOutstandingAmount()).isEqualTo(new BigDecimal("1000.0000"));
        assertThat(bill.getPaidAmount()).isEqualByComparingTo("0");
        assertThat(response.billNumber()).isEqualTo("BL-000001");

        ArgumentCaptor<List<PatientBillItem>> itemsCaptor = ArgumentCaptor.captor();
        verify(itemRepository).saveAll(itemsCaptor.capture());
        PatientBillItem item = itemsCaptor.getValue().get(0);
        assertThat(item.getPatientChargeId()).isEqualTo(chargeId);
        assertThat(item.getServiceNameSnapshot()).isEqualTo("Consultation");
        assertThat(item.getGrossAmount()).isEqualTo(new BigDecimal("1000.0000"));
        assertThat(item.getTotalAmount()).isEqualTo(new BigDecimal("1000.0000"));
        verify(chargeRepository).saveAll(List.of(charge));
        assertThat(charge.getStatus()).isEqualTo("BILLED");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createAppliesPercentageDiscountProportionallyAndRecordsTaxPerItem() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID chargeId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();

        ServiceMaster master = serviceMaster(serviceId, organizationId, "Lab Panel",
                new BigDecimal("2000.0000"), "GST");

        PatientCharge charge = charge(chargeId, master, patientId, branchId, new BigDecimal("1"));
        PatientBillCreateRequest request = new PatientBillCreateRequest(
                patientId, List.of(chargeId), null, null, "PERCENTAGE", "Insurance", new BigDecimal("10"), null,
                new BigDecimal("5"));

        stubContext(organizationId, branchId, "BL-000002");
        when(chargeRepository.findByIdIn(List.of(chargeId))).thenReturn(List.of(charge));
        when(serviceMasterRepository.findById(serviceId)).thenReturn(Optional.of(master));
        savedBill(billId);
        when(authorizationService.currentUserId()).thenReturn(UUID.randomUUID());

        PatientBillResponse response = service.create(request);

        assertThat(response.grossAmount()).isEqualTo(new BigDecimal("2000.0000"));
        assertThat(response.discountAmount()).isEqualTo(new BigDecimal("200.0000"));
        assertThat(response.taxableAmount()).isEqualTo(new BigDecimal("1800.0000"));
        assertThat(response.taxAmount()).isEqualTo(new BigDecimal("90.0000"));
        assertThat(response.grandTotal()).isEqualTo(new BigDecimal("1890.0000"));

        ArgumentCaptor<List<PatientBillItem>> itemsCaptor = ArgumentCaptor.captor();
        verify(itemRepository).saveAll(itemsCaptor.capture());
        PatientBillItem item = itemsCaptor.getValue().get(0);
        assertThat(item.getDiscountAmount()).isEqualTo(new BigDecimal("200.0000"));
        assertThat(item.getTaxableAmount()).isEqualTo(new BigDecimal("1800.0000"));
        assertThat(item.getTaxAmount()).isEqualTo(new BigDecimal("90.0000"));

        ArgumentCaptor<List<PatientTaxRecord>> taxesCaptor = ArgumentCaptor.captor();
        verify(taxRecordRepository).saveAll(taxesCaptor.capture());
        PatientTaxRecord taxRecord = taxesCaptor.getValue().get(0);
        assertThat(taxRecord.getTaxCode()).isEqualTo("GST");
        assertThat(taxRecord.getRate()).isEqualTo(new BigDecimal("5"));
        assertThat(taxRecord.getTaxableAmount()).isEqualTo(new BigDecimal("1800.0000"));
        assertThat(taxRecord.getTaxAmount()).isEqualTo(new BigDecimal("90.0000"));

        verify(discountRepository).save(any(PatientDiscount.class));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createThrowsWhenDiscountExceedsGross() {
        UUID organizationId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID chargeId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();

        ServiceMaster master = serviceMaster(serviceId, organizationId, "Service",
                new BigDecimal("100.0000"), null);

        UUID branchId = UUID.randomUUID();
        PatientCharge charge = charge(chargeId, master, patientId, branchId, new BigDecimal("1"));
        PatientBillCreateRequest request = new PatientBillCreateRequest(
                patientId, List.of(chargeId), null, null, "FIXED", null, null, new BigDecimal("500"), null);

        stubContext(organizationId, branchId, "BL-000003");
        when(chargeRepository.findByIdIn(List.of(chargeId))).thenReturn(List.of(charge));
        when(serviceMasterRepository.findById(serviceId)).thenReturn(Optional.of(master));

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(PatientBill.class));
    }

    @Test
    void genericBillRejectsLaboratoryAndIpdChargesInTheSameInvoice() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID admissionId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        ServiceMaster master = serviceMaster(serviceId, organizationId, "Service",
                new BigDecimal("100.0000"), null);
        PatientCharge ipdCharge = charge(UUID.randomUUID(), master, patientId, branchId, BigDecimal.ONE);
        ipdCharge.setAdmissionId(admissionId);
        PatientCharge labCharge = charge(UUID.randomUUID(), master, patientId, branchId, BigDecimal.ONE);
        labCharge.setAdmissionId(admissionId);
        labCharge.setLaboratoryOrderItemId(UUID.randomUUID());
        List<UUID> chargeIds = List.of(ipdCharge.getId(), labCharge.getId());
        stubContext(organizationId, branchId, "BL-000006");
        when(chargeRepository.findByIdIn(chargeIds)).thenReturn(List.of(ipdCharge, labCharge));
        PatientBillCreateRequest request = new PatientBillCreateRequest(
                patientId, chargeIds, null, admissionId, null, null, null, null, null);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("must be billed separately");
        verify(repository, never()).save(any(PatientBill.class));
    }

    @Test
    void genericBillRejectsLaboratoryAndRadiologyChargesInTheSameInvoice() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        ServiceMaster master = serviceMaster(serviceId, organizationId, "Service",
                new BigDecimal("100.0000"), null);
        PatientCharge labCharge = charge(UUID.randomUUID(), master, patientId, branchId, BigDecimal.ONE);
        labCharge.setLaboratoryOrderItemId(UUID.randomUUID());
        PatientCharge radiologyCharge = charge(UUID.randomUUID(), master, patientId, branchId, BigDecimal.ONE);
        radiologyCharge.setRadiologyOrderId(UUID.randomUUID());
        List<UUID> chargeIds = List.of(labCharge.getId(), radiologyCharge.getId());
        stubContext(organizationId, branchId, "BL-000007");
        when(chargeRepository.findByIdIn(chargeIds)).thenReturn(List.of(labCharge, radiologyCharge));
        PatientBillCreateRequest request = new PatientBillCreateRequest(
                patientId, chargeIds, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("must be billed separately");
        verify(repository, never()).save(any(PatientBill.class));
    }

    @Test
    void createRequiresPermission() {
        doThrow(new com.hms.common.exception.AuthorizationException(
                "ACCESS_DENIED", "Missing required permission: PATIENT_BILL_CREATE"))
                .when(authorizationService).requirePermission("PATIENT_BILL_CREATE");

        PatientBillCreateRequest request = new PatientBillCreateRequest(
                UUID.randomUUID(), List.of(UUID.randomUUID()), null, null, null, null, null, null, null);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(repository, never()).save(any(PatientBill.class));
    }

    @Test
    void createThrowsWhenChargeNotFound() {
        UUID chargeId = UUID.randomUUID();
        stubContext(UUID.randomUUID(), UUID.randomUUID(), "BL-000004");
        when(chargeRepository.findByIdIn(List.of(chargeId))).thenReturn(List.of());

        PatientBillCreateRequest request = new PatientBillCreateRequest(
                UUID.randomUUID(), List.of(chargeId), null, null, null, null, null, null, null);

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).save(any(PatientBill.class));
    }

    @Test
    void createRejectsTooManyChargeIds() {
        stubContext(UUID.randomUUID(), UUID.randomUUID(), "BL-000005");
        List<UUID> chargeIds = new java.util.ArrayList<>();
        for (int i = 0; i < PatientBillCreateRequest.MAX_CHARGE_IDS + 1; i++) {
            chargeIds.add(UUID.randomUUID());
        }
        PatientBillCreateRequest request = new PatientBillCreateRequest(
                UUID.randomUUID(), chargeIds, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class);
        verify(chargeRepository, never()).findByIdIn(any());
        verify(repository, never()).save(any(PatientBill.class));
    }

    @Test
    void issueTransitionsDraftToIssued() {
        UUID billId = UUID.randomUUID();
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(UUID.randomUUID());
        bill.setStatus("DRAFT");
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(repository.findById(billId)).thenReturn(Optional.of(bill));
        when(repository.save(any(PatientBill.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PatientBillResponse response = service.issue(billId);

        assertThat(response.status()).isEqualTo("ISSUED");
        assertThat(response.issuedAt()).isNotNull();
        verify(transitionPolicy).validate("DRAFT", "ISSUED");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void billListRequiresViewPermission() {
        doThrow(new com.hms.common.exception.AuthorizationException("ACCESS_DENIED", "Permission denied"))
                .when(authorizationService).requirePermission("PATIENT_BILL_VIEW");

        assertThatThrownBy(() -> service.list(null, null, 0, 20))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(repository, never()).search(any(), any(), any(), any());
    }

    @Test
    void clinicalOrderInvoiceCreationDoesNotRequireBillViewPermission() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID chargeId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        PatientCharge charge = new PatientCharge();
        charge.setId(chargeId);
        charge.setOrganizationId(organizationId);
        charge.setBranchId(branchId);
        charge.setPatientId(patientId);
        charge.setOpdVisitId(null);
        charge.setLaboratoryOrderItemId(UUID.randomUUID());
        charge.setServiceId(serviceId);
        charge.setQuantity(BigDecimal.ONE);
        charge.setUnitPrice(BigDecimal.TEN);
        charge.setGrossAmount(BigDecimal.TEN);
        charge.setStatus("ACTIVE");
        ServiceMaster serviceMaster = new ServiceMaster();
        serviceMaster.setId(serviceId);
        serviceMaster.setName("CBC");
        stubContext(organizationId, branchId, "BL-TEST");
        AtomicReference<PatientBill> saved = savedBill(billId);
        when(repository.findById(billId)).thenAnswer(invocation -> Optional.of(saved.get()));
        when(chargeRepository.findByIdIn(List.of(chargeId))).thenReturn(List.of(charge));
        when(serviceMasterRepository.findById(serviceId)).thenReturn(Optional.of(serviceMaster));
        when(radiologyJdbc.queryForObject(any(String.class), eq(BigDecimal.class), any(Object[].class)))
                .thenReturn(BigDecimal.ZERO);
        when(radiologyJdbc.queryForObject(any(String.class), eq(String.class), any(Object[].class)))
                .thenReturn("LABORATORY");
        lenient().doThrow(new com.hms.common.exception.AuthorizationException("ACCESS_DENIED", "Permission denied"))
                .when(authorizationService).requirePermission("PATIENT_BILL_VIEW");

        PatientBillResponse response = service.createIssuedForLaboratoryOrder(
                new PatientBillCreateRequest(
                        patientId, List.of(chargeId), null, null, null, null, null, null, null));

        assertThat(response.status()).isEqualTo("ISSUED");
        verify(authorizationService).requireAnyPermission("LAB_ORDER_CREATE", "PATIENT_BILL_CREATE");
        verify(authorizationService, never()).requirePermission("PATIENT_BILL_VIEW");
    }

    @Test
    void receptionistBillDetailUsesTenantAndBranchScopedLookup() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(false);
        when(repository.findByIdAndOrganizationIdAndBranchId(billId, organizationId, branchId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(billId)).isInstanceOf(ResourceNotFoundException.class);
        verify(repository).findByIdAndOrganizationIdAndBranchId(billId, organizationId, branchId);
    }

    @Test
    void crossTenantBillDetailAndListAreDenied() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(false);
        when(repository.findByIdAndOrganizationIdAndBranchId(billId, organizationId, branchId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(billId)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void crossBranchBillMutationUsesScopedLookup() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(false);
        when(repository.findByIdAndOrganizationIdAndBranchId(billId, organizationId, branchId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.issue(billId)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void crossTenantAndCrossBranchBillListUsesTenantScopedSearch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(repository.searchForTenant(eq(organizationId), any(), any(), eq(branchId),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of()));

        assertThat(service.list(null, null, 0, 20).content()).isEmpty();
        verify(repository).searchForTenant(eq(organizationId), any(), any(), eq(branchId),
                any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    void superAdminBillDetailRetainsScopedRepositoryBehavior() {
        UUID billId = UUID.randomUUID();
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(UUID.randomUUID());
        bill.setStatus("DRAFT");
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(repository.findById(billId)).thenReturn(Optional.of(bill));

        assertThat(service.get(billId).id()).isEqualTo(billId);
    }
}
