package com.hms.modules.patientbilling.service;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.patientbilling.dto.response.PatientReceiptResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientReceipt;
import com.hms.modules.patientbilling.mapper.PatientReceiptMapper;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.patientbilling.repository.PatientReceiptRepository;
@Service
public class PatientReceiptService {

    private static final String BILL_NOT_FOUND_CODE = "PATIENT_BILL_NOT_FOUND";
    private static final String PAYMENT_NOT_FOUND_CODE = "PATIENT_PAYMENT_NOT_FOUND";
    private static final String RECEIPT_NOT_FOUND_CODE = "PATIENT_RECEIPT_NOT_FOUND";

    private final PatientReceiptRepository repository;
    private final PatientPaymentRepository paymentRepository;
    private final PatientBillRepository billRepository;
    private final AuthorizationService authorizationService;

    public PatientReceiptService(PatientReceiptRepository repository,
                                 PatientPaymentRepository paymentRepository,
                                 PatientBillRepository billRepository,
                                 AuthorizationService authorizationService) {
        this.repository = repository;
        this.paymentRepository = paymentRepository;
        this.billRepository = billRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientReceiptResponse> list(UUID patientId, int page, int size) {
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(PatientReceipt::getIssuedAt)));
        Page<PatientReceipt> results = repository.search(patientId, branchId, pageRequest);
        return PageResponse.from(results, PatientReceiptMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PatientReceiptResponse get(UUID id) {
        PatientReceipt receipt = repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(RECEIPT_NOT_FOUND_CODE, "Patient receipt not found"));
        PatientPayment payment = paymentRepository.findById(receipt.getPatientPaymentId()).orElseThrow(() ->
                new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "Patient payment not found"));
        PatientBill bill = billRepository.findById(payment.getPatientBillId()).orElseThrow(() ->
                new ResourceNotFoundException(BILL_NOT_FOUND_CODE, "Patient bill not found"));
        authorizationService.requireOrganizationMatch(bill.getOrganizationId());
        return PatientReceiptMapper.toResponse(receipt);
    }
}
