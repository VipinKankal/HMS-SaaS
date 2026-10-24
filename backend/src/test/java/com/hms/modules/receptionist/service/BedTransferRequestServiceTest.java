package com.hms.modules.receptionist.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.ipd.entity.BedAssignment;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.BedAssignmentRepository;
import com.hms.modules.ipd.repository.BedRepository;
import com.hms.modules.ipd.service.BedAssignmentService;
import com.hms.modules.receptionist.entity.BedTransferRequest;
import com.hms.modules.receptionist.repository.BedTransferRequestRepository;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class BedTransferRequestServiceTest {
    private final BedTransferRequestRepository requests = mock(BedTransferRequestRepository.class);
    private final BedAssignmentRepository assignments = mock(BedAssignmentRepository.class);
    private final BedAssignmentService bedAssignmentService = mock(BedAssignmentService.class);
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final AdmissionRepository admissions = mock(AdmissionRepository.class);
    private final BedRepository beds = mock(BedRepository.class);
    private final BedTransferRequestService service = new BedTransferRequestService(
            requests, assignments, bedAssignmentService, authorization, admissions, beds);

    @Test
    void getDoesNotExposeTransferFromAnotherBranch() {
        UUID org = UUID.randomUUID();
        UUID activeBranch = UUID.randomUUID();
        UUID foreignBranch = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        BedTransferRequest request = new BedTransferRequest();
        request.setId(requestId);
        request.setOrganizationId(org);
        request.setBranchId(foreignBranch);
        when(authorization.requireOrganizationId()).thenReturn(org);
        when(authorization.requireBranchId()).thenReturn(activeBranch);
        when(requests.findByIdAndOrganizationId(requestId, org)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.get(requestId)).isInstanceOf(ResourceNotFoundException.class);
        verify(authorization).requirePermission("RECEP_BED_VIEW");
        verifyNoInteractions(assignments, bedAssignmentService, admissions, beds);
    }
}
