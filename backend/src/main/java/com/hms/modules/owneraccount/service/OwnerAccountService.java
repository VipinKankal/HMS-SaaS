package com.hms.modules.owneraccount.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.ConflictException;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.invitation.entity.HospitalOwnerInvitation;
import com.hms.modules.invitation.repository.HospitalOwnerInvitationRepository;
import com.hms.security.AuthorizationService;
import com.hms.modules.audit.service.AuditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.Instant;

@Service
public class OwnerAccountService {

    private final UserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final HospitalOwnerInvitationRepository invitationRepository;
    private final AuthorizationService authorization;
    private final AuditService audit;
    private final PasswordEncoder passwordEncoder;

    public OwnerAccountService(UserRepository userRepository,
                               UserCredentialRepository credentialRepository,
                               HospitalOwnerInvitationRepository invitationRepository,
                               AuthorizationService authorization, AuditService audit,
                               PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.invitationRepository = invitationRepository;
        this.authorization = authorization;
        this.audit = audit;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User setupPassword(String token, String email, String password, String firstName, String lastName) {
        HospitalOwnerInvitation invitation = invitationRepository.findByTokenHash(hashToken(token))
                .orElseThrow(() -> new ResourceNotFoundException("INVITATION_TOKEN_INVALID", "Invalid or expired invitation token"));
        if (!invitation.getEmail().equalsIgnoreCase(email)) {
            throw new ConflictException("EMAIL_MISMATCH", "Email does not match invitation recipient");
        }
        if (Instant.now().isAfter(invitation.getExpiresAt())) {
            throw new ConflictException("INVITATION_EXPIRED", "Invitation token has expired");
        }
        if ("ACCEPTED".equals(invitation.getStatus())) {
            throw new ConflictException("INVITATION_ALREADY_ACCEPTED", "Invitation has already been accepted");
        }
        User user = new User();
        user.setOrganizationId(invitation.getOrganizationId());
        user.setEmail(email);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setPhone(invitation.getBranchId() != null ? null : null);
        user.setStatus("ACTIVE");
        User saved = userRepository.save(user);
        UserCredential credential = new UserCredential();
        credential.setUserId(saved.getId());
        credential.setPasswordHash(passwordEncoder.encode(password));
        credential.setFailedAttempts(0);
        credential.setMustChangePassword(false);
        credential.setPasswordChangedAt(Instant.now());
        credentialRepository.save(credential);
        invitation.setStatus("ACCEPTED");
        invitation.setAcceptedAt(Instant.now());
        invitationRepository.save(invitation);
        return saved;
    }

    private static String hashToken(String token) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Cannot hash token", e);
        }
    }
}
