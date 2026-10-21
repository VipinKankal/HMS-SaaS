package com.hms.modules.patientportal.entity;

import java.util.UUID;

/**
 * Identity resolved for the current portal request. The patient id is always
 * derived from the authenticated portal account, never from the client.
 */
public record PortalSession(
        String sessionToken,
        UUID accountId,
        UUID patientId,
        UUID organizationId
) {
}