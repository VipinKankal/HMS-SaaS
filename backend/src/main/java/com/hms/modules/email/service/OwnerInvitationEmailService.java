package com.hms.modules.email.service;

import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class OwnerInvitationEmailService {

    private final EmailOutboxService emailService;
    private final OrganizationRepository organizationRepository;
    private final AuthorizationService authorization;

    public OwnerInvitationEmailService(EmailOutboxService emailService,
                                       OrganizationRepository organizationRepository,
                                       AuthorizationService authorization) {
        this.emailService = emailService;
        this.organizationRepository = organizationRepository;
        this.authorization = authorization;
    }

    @Transactional
    public void sendRegistrationConfirmation(UUID organizationId, String ownerEmail, String ownerName,
                                             String hospitalName, String hospitalCode) {
        authorization.requireRole("SUPER_ADMIN");
        emailService.queueEmail(
                ownerEmail, ownerName, "HOSPITAL_REGISTRATION_SUCCESS",
                Map.of("hospitalName", hospitalName, "hospitalCode", hospitalCode, "ownerName", ownerName),
                organizationId, "HOSPITAL_REGISTRATION", organizationId, null, null, Instant.now());
    }

    @Transactional
    public void sendOwnerPasswordSetupInvitation(UUID organizationId, UUID branchId, UUID invitationId,
                                                 String ownerEmail, String ownerName, String expiresInDays,
                                                 Instant scheduledAt) {
        authorization.requireRole("SUPER_ADMIN");
        String organizationName = organizationRepository.findById(organizationId)
                .map(organization -> organization.getName()).orElse("");
        Map<String, Object> templateVariables = new java.util.HashMap<>();
        templateVariables.put("organizationName", organizationName);
        templateVariables.put("expiresInDays", expiresInDays);
        templateVariables.put("inviteUrl", "__HMS_INVITATION_URL_" + invitationId + "__");
        emailService.queueEmail(
                ownerEmail, ownerName, "HOSPITAL_OWNER_INVITATION",
                templateVariables,
                invitationId, "OWNER_PASSWORD_SETUP", organizationId, branchId, null, scheduledAt);
    }

    @Transactional
    public void sendAdminPasswordSetupInvitation(String adminEmail, String adminName, UUID invitationId,
                                                 String expiresInDays, UUID organizationId, UUID branchId, UUID actorId) {
        authorization.requireRole("SUPER_ADMIN");
        Map<String, Object> templateVariables = new java.util.HashMap<>();
        templateVariables.put("adminName", adminName);
        templateVariables.put("inviteUrl", "__HMS_INVITATION_URL_" + invitationId + "__");
        templateVariables.put("expiresInDays", expiresInDays);
        emailService.queueEmail(
                adminEmail, adminName, "HOSPITAL_ADMIN_INVITATION",
                templateVariables,
                invitationId, "ADMIN_PASSWORD_SETUP", organizationId, branchId, actorId, Instant.now());
    }
}
