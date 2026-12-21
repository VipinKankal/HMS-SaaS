package com.hms.modules.patientbilling.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.dto.request.PatientPaymentWebhookRequest;
import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientPaymentCollection;
import com.hms.modules.patientbilling.entity.PatientPaymentTransaction;
import com.hms.modules.patientbilling.entity.PatientReceipt;
import com.hms.modules.patientbilling.entity.PaymentMethod;
import com.hms.modules.patientbilling.mapper.PatientPaymentMapper;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentCollectionRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentTransactionRepository;
import com.hms.modules.patientbilling.repository.PatientReceiptRepository;
import com.hms.modules.patientbilling.repository.PaymentMethodRepository;
import com.hms.modules.user.repository.UserRepository;

@Service
public class PatientPaymentService {
    private final com.hms.modules.ipd.service.IpdBillPolicy ipdPolicy;

    private static final String BILL_NOT_FOUND_CODE = "PATIENT_BILL_NOT_FOUND";
    private static final String PAYMENT_NOT_FOUND_CODE = "PATIENT_PAYMENT_NOT_FOUND";
    private static final String METHOD_NOT_FOUND_CODE = "PAYMENT_METHOD_NOT_FOUND";
    private static final String PERMISSION_CREATE = "PATIENT_PAYMENT_CREATE";
    private static final String PERMISSION_VIEW = "PATIENT_PAYMENT_VIEW";
    private static final String AUDIT_MODULE = "BILLING";
    private static final String AUDIT_ENTITY_TYPE = "PatientPayment";
    private static final String SEQUENCE_PAYMENT = "PATIENT_PAYMENT";
    private static final String PAYMENT_PREFIX = "PAY-";
    private static final String SEQUENCE_RECEIPT = "PATIENT_RECEIPT";
    private static final String RECEIPT_PREFIX = "RCP-";
    private static final String STATUS_ISSUED = "ISSUED";
    private static final String STATUS_SUCCESS = "SUCCESS";
    private static final String STATUS_COMPLETED = "COMPLETED";

    private final PatientPaymentRepository repository;
    private final PatientPaymentCollectionRepository collectionRepository;
    private final PatientBillRepository billRepository;
    private final PatientReceiptRepository receiptRepository;
    private final PatientPaymentTransactionRepository transactionRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final UserRepository userRepository;

    public PatientPaymentService(PatientPaymentRepository repository,
            PatientPaymentCollectionRepository collectionRepository,
            PatientBillRepository billRepository,
            PatientReceiptRepository receiptRepository,
            PatientPaymentTransactionRepository transactionRepository,
            PaymentMethodRepository paymentMethodRepository,
            NumberingService numberingService,
            AuthorizationService authorizationService,
            AuditService auditService,
            UserRepository userRepository,
            com.hms.modules.ipd.service.IpdBillPolicy ipdPolicy) {
        this.repository = repository;
        this.collectionRepository = collectionRepository;
        this.billRepository = billRepository;
        this.receiptRepository = receiptRepository;
        this.transactionRepository = transactionRepository;
        this.paymentMethodRepository = paymentMethodRepository;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.userRepository = userRepository;
        this.ipdPolicy = ipdPolicy;
    }

    @Transactional
    public PatientPaymentResponse create(UUID billId, PatientPaymentRequest request) {
        return createInternal(billId, request, null);
    }

    @Transactional
    public PatientPaymentResponse create(
            UUID billId, PatientPaymentRequest request, UUID mixedCollectionId) {
        return createInternal(billId, request, mixedCollectionId);
    }

    private PatientPaymentResponse createInternal(
            UUID billId, PatientPaymentRequest request, UUID mixedCollectionId) {
        if (request == null) {
            throw new ResourceNotFoundException("PATIENT_PAYMENT_REQUEST_NOT_FOUND",
                    "Patient payment request not found");
        }
        authorizationService.requireHmsProduct();
        if (!authorizationService.hasRole("RECEPTIONIST")) {
            throw new com.hms.common.exception.AuthorizationException(
                    "PAYMENT_COLLECTION_ROLE_REQUIRED",
                    "Only a hospital receptionist can collect patient payments");
        }
        authorizationService.requirePermission(PERMISSION_CREATE);
        PatientBill bill = billRepository.findForUpdate(billId)
                .orElseThrow(() -> new ResourceNotFoundException(BILL_NOT_FOUND_CODE, "Patient bill not found"));
        requireBillAccess(bill);
        String currencyCode = requireCurrencyCode(request.currencyCode());
        ipdPolicy.requirePaymentCurrency(bill.getId(), currencyCode);
        if (!STATUS_ISSUED.equals(bill.getStatus())) {
            throw new ConflictException("PATIENT_PAYMENT_BILL_NOT_ISSUED",
                    "Payment is only allowed on issued bills");
        }
        BigDecimal outstanding = bill.getOutstandingAmount() == null ? BigDecimal.ZERO : bill.getOutstandingAmount();
        if (request.amount() == null || request.amount().signum() <= 0 || request.amount().scale() > 4
                || request.amount().compareTo(outstanding) > 0) {
            throw new ConflictException("PATIENT_PAYMENT_EXCEEDS_OUTSTANDING",
                    "Payment amount cannot exceed the outstanding amount");
        }
        PaymentMethod method = paymentMethodRepository.findById(request.paymentMethodId())
                .orElseThrow(() -> new ResourceNotFoundException(METHOD_NOT_FOUND_CODE, "Payment method not found"));
        authorizationService.requireOrganizationMatch(method.getOrganizationId());

        PatientPaymentCollection collection = prepareCollection(bill, currencyCode, mixedCollectionId);
        PatientPayment payment = new PatientPayment();
        payment.setPatientBillId(bill.getId());
        payment.setPatientId(bill.getPatientId());
        payment.setPatientPaymentCollectionId(collection.getId());
        payment.setPaymentMethodId(request.paymentMethodId());
        payment.setAmount(request.amount());
        payment.setCurrencyCode(currencyCode);
        payment.setStatus(STATUS_SUCCESS);
        payment.setPaidAt(Instant.now());
        payment.setReferenceNumber(request.referenceNumber() == null || request.referenceNumber().isBlank()
                ? numberingService.next(SEQUENCE_PAYMENT, bill.getOrganizationId(), bill.getBranchId(), PAYMENT_PREFIX)
                : request.referenceNumber());
        payment.setMixedCollectionId(mixedCollectionId);
        Instant now = Instant.now();
        payment.setCreatedAt(now);
        payment.setUpdatedAt(now);
        PatientPayment saved = repository.save(payment);
        addSuccessfulAmount(collection, saved.getAmount());
        applyPaymentToBill(bill, saved.getAmount());
        issueReceipt(saved, bill);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_PAYMENT_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return toAttributedResponse(saved);
    }

    private PatientPaymentResponse toAttributedResponse(PatientPayment payment) {
        PatientPaymentCollection collection = collectionRepository.findById(payment.getPatientPaymentCollectionId())
                .orElse(null);
        return PatientPaymentMapper.toResponse(
                payment, collection, collection == null ? null : collection.getCollectedByName());
    }

    private String requireCurrencyCode(String currencyCode) {
        if (currencyCode == null || !currencyCode.trim().matches("[A-Za-z]{3}")) {
            throw new BusinessValidationException("INVALID_PAYMENT_CURRENCY",
                    "Payment currency must be a valid three-letter currency code");
        }

        return currencyCode.trim().toUpperCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientPaymentResponse> list(UUID patientId, String status, int page, int size) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "paidAt"));
        Page<PatientPayment> results = repository.search(patientId, status, branchId, pageRequest);
        return PageResponse.from(results, this::toAttributedResponse);
    }

    @Transactional(readOnly = true)
    public List<PatientPaymentResponse> listByBill(UUID billId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        PatientBill bill = requireBill(billId);
        requireBillAccess(bill);
        return repository.findByPatientBillId(billId).stream().map(this::toAttributedResponse).toList();
    }

    @Transactional(readOnly = true)
    public PatientPaymentResponse get(UUID paymentId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        PatientPayment payment = require(paymentId);
        requirePaymentInBranch(payment);
        return toAttributedResponse(payment);
    }

    @Transactional
    public PatientPaymentResponse completeFromGateway(PatientPaymentWebhookRequest request) {
        if (request.status() == null || !java.util.Set.of("SUCCESS", "FAILED", "PENDING").contains(request.status())) {
            throw new com.hms.common.exception.BusinessValidationException("INVALID_GATEWAY_STATUS",
                    "Unsupported payment callback status");
        }
        PatientPaymentTransaction transaction = transactionRepository
                .findByReferenceForUpdate(request.transactionReference())
                .orElseThrow(() -> new ResourceNotFoundException("PAYMENT_TRANSACTION_NOT_FOUND",
                        "Payment transaction not found"));
        if (!request.paymentId().equals(transaction.getPatientPaymentId())) {
            throw new ConflictException("PAYMENT_TRANSACTION_MISMATCH",
                    "Payment transaction does not match the payment");
        }
        PatientPayment payment = repository.findForUpdate(request.paymentId())
                .orElseThrow(() -> new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "Patient payment not found"));

        if ("SUCCESS".equals(request.status())
                && (STATUS_SUCCESS.equals(payment.getStatus()) || STATUS_COMPLETED.equals(payment.getStatus()))) {
            return toAttributedResponse(payment);
        }

        PatientBill bill = billRepository.findForUpdate(payment.getPatientBillId())
                .orElseThrow(() -> new ResourceNotFoundException(BILL_NOT_FOUND_CODE, "Patient bill not found"));

        if ("SUCCESS".equals(request.status())) {
            ipdPolicy.requirePaymentCurrency(bill.getId(), payment.getCurrencyCode());
            if (!"PENDING".equals(payment.getStatus())) {
                throw new ConflictException("INVALID_PAYMENT_STATE", "Payment callback cannot change this state");
            }
            if ("FAILED".equals(transaction.getStatus())) {
                throw new ConflictException("INVALID_PAYMENT_STATE", "A failed payment attempt cannot be completed");
            }
            if (payment.getAmount() == null || payment.getAmount().signum() <= 0 || transaction.getAmount() == null
                    || transaction.getAmount().compareTo(payment.getAmount()) != 0) {
                throw new ConflictException("PAYMENT_AMOUNT_MISMATCH",
                        "Payment attempt amount does not match the payment");
            }
            BigDecimal outstanding = bill.getOutstandingAmount() == null ? BigDecimal.ZERO
                    : bill.getOutstandingAmount();
            if (payment.getAmount().compareTo(outstanding) > 0) {
                throw new ConflictException("PATIENT_PAYMENT_EXCEEDS_OUTSTANDING",
                        "Payment amount cannot exceed the outstanding amount");
            }
            payment.setStatus(STATUS_SUCCESS);
            payment.setPaidAt(Instant.now());
            payment.setUpdatedAt(Instant.now());
            PatientPayment saved = repository.save(payment);
            addSuccessfulAmount(
                    collectionRepository.findForUpdate(payment.getPatientPaymentCollectionId())
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "PATIENT_PAYMENT_COLLECTION_NOT_FOUND", "Payment collection not found")),
                    saved.getAmount());
            applyPaymentToBill(bill, saved.getAmount());
            issueReceipt(saved, bill);
            auditService.record(new AuditService.AuditEntry(AUDIT_MODULE, "PATIENT_PAYMENT_WEBHOOK", AUDIT_ENTITY_TYPE,
                    saved.getId(), saved.getPatientId(), bill.getOrganizationId(), bill.getBranchId(), null, null,
                    null));
            return toAttributedResponse(saved);
        }

        if ("FAILED".equals(request.status())) {
            if (!"PENDING".equals(payment.getStatus())) {
                throw new ConflictException("INVALID_PAYMENT_STATE", "Payment callback cannot change this state");
            }
            if (payment.getAmount() == null || payment.getAmount().signum() <= 0 || transaction.getAmount() == null
                    || transaction.getAmount().compareTo(payment.getAmount()) != 0) {
                throw new ConflictException("PAYMENT_AMOUNT_MISMATCH",
                        "Payment attempt amount does not match the payment");
            }
            transaction.setGatewayResponseCode(request.gatewayResponseCode());
            transaction.setGatewayRequestId(request.gatewayRequestId());
            transaction.setStatus(request.status());
            transaction.setUpdatedAt(Instant.now());
            if (!"PENDING".equals(request.status()))
                transaction.setCompletedAt(Instant.now());
            transactionRepository.save(transaction);

            // BWF-143: Create new transaction on retry, do not overwrite the failed
            // transaction
            String newTransactionRef = numberingService.next("PATIENT_PAYMENT_TRANSACTION", bill.getOrganizationId(),
                    bill.getBranchId(), "TXN-");
            PatientPaymentTransaction newTransaction = new PatientPaymentTransaction();
            newTransaction.setPatientPaymentId(payment.getId());
            newTransaction.setAmount(transaction.getAmount());
            newTransaction.setStatus("FAILED");
            newTransaction.setGatewayResponseCode(request.gatewayResponseCode());
            newTransaction.setGatewayRequestId(request.gatewayRequestId());
            newTransaction.setReferenceNumber(newTransactionRef);
            newTransaction.setCreatedAt(Instant.now());
            newTransaction.setUpdatedAt(Instant.now());
            transactionRepository.save(newTransaction);

            return toAttributedResponse(payment);
        }

        if ("PENDING".equals(request.status())) {
            if (!"PENDING".equals(payment.getStatus())
                    || ("FAILED".equals(transaction.getStatus()) && !"FAILED".equals(request.status()))) {
                throw new ConflictException("INVALID_PAYMENT_STATE", "Payment callback cannot change this state");
            }
            if (payment.getAmount() == null || payment.getAmount().signum() <= 0 || transaction.getAmount() == null
                    || transaction.getAmount().compareTo(payment.getAmount()) != 0) {
                throw new ConflictException("PAYMENT_AMOUNT_MISMATCH",
                        "Payment attempt amount does not match the payment");
            }
            transaction.setGatewayResponseCode(request.gatewayResponseCode());
            transaction.setGatewayRequestId(request.gatewayRequestId());
            transaction.setStatus(request.status());
            transaction.setUpdatedAt(Instant.now());
            if (!"PENDING".equals(request.status()))
                transaction.setCompletedAt(Instant.now());
            transactionRepository.save(transaction);
            return toAttributedResponse(payment);
        }

        return toAttributedResponse(payment);
    }

    private void applyPaymentToBill(PatientBill bill, BigDecimal amount) {
        BigDecimal paid = (bill.getPaidAmount() == null ? BigDecimal.ZERO : bill.getPaidAmount()).add(amount);
        BigDecimal grandTotal = bill.getGrandTotal() == null ? BigDecimal.ZERO : bill.getGrandTotal();
        BigDecimal outstanding = bill.getOutstandingAmount() == null
                ? grandTotal.subtract(bill.getPaidAmount() == null ? BigDecimal.ZERO : bill.getPaidAmount())
                : bill.getOutstandingAmount();
        outstanding = outstanding.subtract(amount);
        if (outstanding.signum() < 0) {
            outstanding = BigDecimal.ZERO;
        }
        bill.setPaidAmount(paid);
        bill.setOutstandingAmount(outstanding);
        bill.setUpdatedAt(Instant.now());
        billRepository.save(bill);
    }

    private PatientPaymentCollection prepareCollection(
            PatientBill bill, String currencyCode, UUID mixedCollectionId) {
        Instant now = Instant.now();
        UUID collectedBy = authorizationService.currentUserId();
        com.hms.modules.user.entity.User collector = userRepository.findById(collectedBy)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "PAYMENT_COLLECTOR_NOT_FOUND", "Authenticated payment collector was not found"));
        if (!bill.getOrganizationId().equals(collector.getOrganizationId())) {
            throw new com.hms.common.exception.AuthorizationException(
                    "PAYMENT_COLLECTOR_ORGANIZATION_MISMATCH",
                    "Authenticated payment collector belongs to a different organization");
        }
        String collectedByName = java.util.stream.Stream.of(
                collector.getFirstName(), collector.getMiddleName(), collector.getLastName())
                .filter(name -> name != null && !name.isBlank())
                .collect(java.util.stream.Collectors.joining(" "));
        if (collectedByName.isBlank()) collectedByName = collector.getEmail();
        String collectedByRole = String.join(", ",
                authorizationService.currentUser().roles().stream().sorted().toList());
        if (collectedByName == null || collectedByName.isBlank() || collectedByName.length() > 200
                || collectedByRole.isBlank() || collectedByRole.length() > 500) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "PAYMENT_COLLECTOR_AUDIT_INCOMPLETE",
                    "Authenticated payment collector name and role are required");
        }
        PatientPaymentCollection collection;
        if (mixedCollectionId == null) {
            collection = new PatientPaymentCollection();
            collection.setId(UUID.randomUUID());
            collection.setCollectionType("SINGLE");
            collection.setTotalAmount(BigDecimal.ZERO);
            collection.setOrganizationId(bill.getOrganizationId());
            collection.setBranchId(bill.getBranchId());
            collection.setPatientBillId(bill.getId());
            collection.setPatientId(bill.getPatientId());
            collection.setCurrencyCode(currencyCode);
            collection.setCollectedAt(now);
            collection.setCollectedBy(collectedBy);
            collection.setCollectedByName(collectedByName);
            collection.setCollectedByRole(collectedByRole);
            collection.setCreatedAt(now);
            return collectionRepository.save(collection);
        }

        collection = collectionRepository.findForUpdate(mixedCollectionId).orElse(null);
        if (collection != null) {
            if (!"MIXED".equals(collection.getCollectionType())
                    || !bill.getOrganizationId().equals(collection.getOrganizationId())
                    || !bill.getBranchId().equals(collection.getBranchId())
                    || !bill.getId().equals(collection.getPatientBillId())
                    || !java.util.Objects.equals(bill.getPatientId(), collection.getPatientId())
                    || !currencyCode.equalsIgnoreCase(collection.getCurrencyCode())) {
                throw new ConflictException("PATIENT_PAYMENT_COLLECTION_SCOPE_MISMATCH",
                        "Payment tender does not match its collection scope");
            }
            return collection;
        }

        collection = new PatientPaymentCollection();
        collection.setId(mixedCollectionId);
        collection.setCollectionType("MIXED");
        collection.setTotalAmount(BigDecimal.ZERO);
        collection.setOrganizationId(bill.getOrganizationId());
        collection.setBranchId(bill.getBranchId());
        collection.setPatientBillId(bill.getId());
        collection.setPatientId(bill.getPatientId());
        collection.setCurrencyCode(currencyCode);
        collection.setCollectedAt(now);
        collection.setCollectedBy(collectedBy);
        collection.setCollectedByName(collectedByName);
        collection.setCollectedByRole(collectedByRole);
        collection.setCreatedAt(now);
        return collectionRepository.save(collection);
    }

    private void addSuccessfulAmount(PatientPaymentCollection collection, BigDecimal amount) {
        collection.setTotalAmount(
                (collection.getTotalAmount() == null ? BigDecimal.ZERO : collection.getTotalAmount()).add(amount));
        collectionRepository.save(collection);
    }

    private void issueReceipt(PatientPayment payment, PatientBill bill) {
        PatientReceipt receipt = new PatientReceipt();
        receipt.setPatientPaymentId(payment.getId());
        receipt.setPatientBillId(bill.getId());
        receipt.setOrganizationId(bill.getOrganizationId());
        receipt.setBranchId(bill.getBranchId());
        receipt.setReceiptNumber(numberingService.next(SEQUENCE_RECEIPT, bill.getOrganizationId(), bill.getBranchId(),
                RECEIPT_PREFIX));
        if (receiptRepository.findByPatientPaymentId(payment.getId()).isEmpty()) {
            receipt.setIssuedAt(payment.getPaidAt());
            receipt.setCreatedAt(Instant.now());
            receipt.setRemainingBalanceSnapshot(bill.getOutstandingAmount());
            receiptRepository.save(receipt);
        }
    }

    private void requirePaymentInBranch(PatientPayment payment) {
        PatientBill bill = requireBill(payment.getPatientBillId());
        requireBillAccess(bill);
    }

    private void requireBillAccess(PatientBill bill) {
        authorizationService.requireOrganizationMatch(bill.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(bill.getBranchId())) {
            throw new ResourceNotFoundException(BILL_NOT_FOUND_CODE, "Patient bill not found");
        }
    }

    private PatientBill requireBill(UUID id) {
        return billRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(BILL_NOT_FOUND_CODE, "Patient bill not found"));
    }

    private PatientPayment require(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "Patient payment not found"));
    }
}
