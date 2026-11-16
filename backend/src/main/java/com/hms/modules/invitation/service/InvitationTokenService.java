package com.hms.modules.invitation.service;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Service;

import com.hms.modules.invitation.entity.HospitalOwnerInvitation;

/** Recreates invitation bearer tokens without persisting their raw value. */
@Service
public class InvitationTokenService {
    private final byte[] signingKey;

    public InvitationTokenService(KeyPair jwtKeyPair) {
        this.signingKey = jwtKeyPair.getPrivate().getEncoded();
    }

    public String tokenFor(HospitalOwnerInvitation invitation) {
        String claims = invitation.getId() + "\n" + invitation.getOrganizationId() + "\n"
                + invitation.getRoleCode() + "\n" + invitation.getExpiresAt().toEpochMilli();
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(claims.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException("Could not generate invitation token", exception);
        }
    }
}
