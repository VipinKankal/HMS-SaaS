package com.hms.modules.staff;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.staff.controller.StaffController;
import com.hms.modules.staff.dto.request.StaffInvitationAcceptRequest;
import com.hms.modules.staff.dto.request.StaffOnboardRequest;
import com.hms.modules.staff.dto.response.StaffInvitationAcceptResponse;
import com.hms.modules.staff.dto.response.StaffInvitationResponse;
import com.hms.modules.staff.dto.response.StaffInvitationValidateResponse;
import com.hms.modules.staff.dto.response.StaffOnboardResponse;
import com.hms.modules.staff.service.StaffAccessService;
import com.hms.modules.staff.service.StaffAuditHistoryService;
import com.hms.modules.staff.service.StaffChecklistService;
import com.hms.modules.staff.service.StaffDocumentService;
import com.hms.modules.staff.service.StaffInvitationService;
import com.hms.modules.staff.service.StaffOnboardingService;
import com.hms.modules.staff.service.StaffRoleChangeService;
import com.hms.modules.staff.service.StaffRemovalService;
import com.hms.modules.staff.service.StaffScopeService;
import com.hms.modules.staff.service.StaffShiftService;

@ExtendWith(MockitoExtension.class)
class StaffControllerWebTest {

    @Mock
    private StaffOnboardingService onboardingService;

    @Mock
    private StaffInvitationService invitationService;

    @Mock
    private com.hms.modules.staff.service.StaffDirectoryService directoryService;

    @Mock
    private StaffAccessService accessService;

    @Mock
    private StaffRoleChangeService roleChangeService;

    @Mock
    private StaffShiftService shiftService;

    @Mock
    private StaffChecklistService checklistService;

    @Mock
    private StaffDocumentService documentService;

    @Mock
    private StaffAuditHistoryService auditHistoryService;

    @Mock
    private StaffScopeService scope;

    @Mock
    private StaffRemovalService removalService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new StaffController(
                        onboardingService, invitationService, directoryService,
                        accessService, roleChangeService, shiftService, checklistService,
                        documentService, auditHistoryService, scope, removalService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void onboardReturnsCreatedEnvelope() throws Exception {
        UUID staffId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();
        Instant expiresAt = Instant.now().plusSeconds(3600);
        when(onboardingService.onboard(any(StaffOnboardRequest.class)))
                .thenReturn(new StaffOnboardResponse(staffId, organizationId, branchId,
                        "nurse@hospital.local", "RECEPTIONIST", "ACTIVE", "PENDING_ACTIVATION",
                        invitationId, "SENT", expiresAt));

        mockMvc.perform(post("/api/v1/staff/onboarding")
                        .contentType("application/json")
                        .content("{\"firstName\":\"Nina\",\"lastName\":\"Nurse\","
                                + "\"email\":\"nurse@hospital.local\",\"roleCode\":\"RECEPTIONIST\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.staffId").value(staffId.toString()))
                .andExpect(jsonPath("$.data.accountStatus").value("PENDING_ACTIVATION"))
                .andExpect(jsonPath("$.data.invitationStatus").value("SENT"));
    }

    @Test
    void onboardWithoutEmailReturnsValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/staff/onboarding")
                        .contentType("application/json")
                        .content("{\"firstName\":\"Nina\",\"lastName\":\"Nurse\",\"roleCode\":\"RECEPTIONIST\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void removeRequiresAnAuditReason() throws Exception {
        mockMvc.perform(post("/api/v1/staff/" + UUID.randomUUID() + "/remove")
                        .contentType("application/json")
                        .content("{\"reason\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(removalService);
    }

    @Test
    void listReturnsStandardEnvelopeAndEchoesRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        when(invitationService.list(any(), any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/staff/invitations")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void listOutsideBranchScopeReturnsForbidden() throws Exception {
        when(invitationService.list(any(), any(), anyInt(), anyInt()))
                .thenThrow(new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied"));

        mockMvc.perform(get("/api/v1/staff/invitations"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("BRANCH_ACCESS_DENIED"));
    }

    @Test
    void validateReturnsPublicPreview() throws Exception {
        when(invitationService.validate("raw-token", "citycare.localhost"))
                .thenReturn(new StaffInvitationValidateResponse(
                        UUID.randomUUID(), "City Hospital", UUID.randomUUID(), "Main Branch",
                        "nurse@hospital.local", "RECEPTIONIST", "SENT",
                        Instant.now().plusSeconds(3600), true));

        mockMvc.perform(get("/api/v1/staff/invitations/validate").header("Host", "citycare.localhost")
                        .param("token", "raw-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.roleCode").value("RECEPTIONIST"))
                .andExpect(jsonPath("$.data.organizationName").value("City Hospital"));
    }

    @Test
    void acceptReturnsActivatedAccount() throws Exception {
        UUID staffId = UUID.randomUUID();
        when(invitationService.accept(any(StaffInvitationAcceptRequest.class), org.mockito.ArgumentMatchers.eq("citycare.localhost")))
                .thenReturn(new StaffInvitationAcceptResponse(staffId, UUID.randomUUID(),
                        UUID.randomUUID(), "nurse@hospital.local", "RECEPTIONIST", "ACTIVE"));

        mockMvc.perform(post("/api/v1/staff/invitations/accept")
                        .header("Host", "citycare.localhost")
                        .contentType("application/json")
                        .content("{\"token\":\"raw-token\",\"password\":\"Str0ngPass!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.staffId").value(staffId.toString()));
    }

    @Test
    void acceptWithShortPasswordReturnsValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/staff/invitations/accept")
                        .contentType("application/json")
                        .content("{\"token\":\"raw-token\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void acceptExpiredInvitationReturnsBusinessError() throws Exception {
        when(invitationService.accept(any(StaffInvitationAcceptRequest.class), org.mockito.ArgumentMatchers.eq("localhost")))
                .thenThrow(new BusinessValidationException("INVITATION_EXPIRED",
                        "This invitation has expired"));

        mockMvc.perform(post("/api/v1/staff/invitations/accept")
                        .header("Host", "localhost")
                        .contentType("application/json")
                        .content("{\"token\":\"raw-token\",\"password\":\"Str0ngPass!\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVITATION_EXPIRED"));
    }

    @Test
    void resendReturnsUpdatedInvitation() throws Exception {
        UUID id = UUID.randomUUID();
        when(invitationService.resend(id)).thenReturn(new StaffInvitationResponse(
                id, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "nurse@hospital.local", "RECEPTIONIST", null, "SENT", 1,
                Instant.now().plusSeconds(3600), Instant.now(), null, null,
                Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/staff/invitations/{id}/resend", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.status").value("SENT"))
                .andExpect(jsonPath("$.data.resendCount").value(1));
    }

    @Test
    void revokeReturnsRevokedInvitation() throws Exception {
        UUID id = UUID.randomUUID();
        when(invitationService.revoke(id)).thenReturn(new StaffInvitationResponse(
                id, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "nurse@hospital.local", "RECEPTIONIST", null, "REVOKED", 0,
                Instant.now().plusSeconds(3600), Instant.now(), null, Instant.now(),
                Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/staff/invitations/{id}/revoke", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVOKED"));
    }

    @Test
    void getUnknownInvitationReturnsNotFound() throws Exception {
        UUID id = UUID.randomUUID();
        when(invitationService.get(id))
                .thenThrow(new ResourceNotFoundException("INVITATION_NOT_FOUND", "Invitation not found"));

        mockMvc.perform(get("/api/v1/staff/invitations/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("INVITATION_NOT_FOUND"));
    }
}
